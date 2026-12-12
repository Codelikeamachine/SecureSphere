package com.securesphere.service;

import com.securesphere.model.Dependency;
import com.securesphere.model.Project;
import com.securesphere.model.Vulnerability;
import com.securesphere.repository.DependencyRepository;
import com.securesphere.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import javax.xml.XMLConstants;
import java.util.ArrayList;
import java.util.List;

@Service
public class PomIngestionService {

    private final DependencyRepository dependencyRepository;
    private final ProjectRepository projectRepository;
    private final NvdService nvdService;

    public PomIngestionService(DependencyRepository dependencyRepository, ProjectRepository projectRepository, NvdService nvdService) {
        this.dependencyRepository = dependencyRepository;
        this.projectRepository = projectRepository;
        this.nvdService = nvdService;
    }

    @Transactional
    public List<Dependency> ingestPom(MultipartFile file, Long projectId) throws Exception {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        InputStream inputStream = file.getInputStream();
        Document doc = builder.parse(inputStream);

        doc.getDocumentElement().normalize();

        List<Dependency> dependencies = new ArrayList<>();

        NodeList dependencyNodes = doc.getElementsByTagName("dependency");
        for (int i = 0; i < dependencyNodes.getLength(); i++) {
            Element depElement = (Element) dependencyNodes.item(i);
            String groupId = getElementValue(depElement, "groupId");
            String artifactId = getElementValue(depElement, "artifactId");
            String version = getElementValue(depElement, "version");

            if (groupId != null && artifactId != null && version != null) {
                Dependency dependency = dependencyRepository.findByGroupIdAndArtifactIdAndVersion(groupId, artifactId, version)
                        .orElseGet(() -> {
                            Dependency newDep = new Dependency();
                            newDep.setGroupId(groupId);
                            newDep.setArtifactId(artifactId);
                            newDep.setVersion(version);
                            return dependencyRepository.save(newDep);
                        });
                dependencies.add(dependency);
                // Add to project_dependency if not exists
                if (!project.getDependencies().contains(dependency)) {
                    project.getDependencies().add(dependency);
                }
                // Fetch vulnerabilities
                String cpeName = "cpe:2.3:a:" + groupId.replace(".", ":") + ":" + artifactId + ":" + version;
                List<Vulnerability> vulnerabilities = nvdService.fetchVulnerabilities(cpeName);
                for (Vulnerability vuln : vulnerabilities) {
                    if (!dependency.getVulnerabilities().contains(vuln)) {
                        dependency.getVulnerabilities().add(vuln);
                    }
                }
                dependencyRepository.save(dependency);
            }
        }

        projectRepository.save(project);
        return dependencies;
    }

    private String getElementValue(Element element, String tagName) {
        NodeList nodeList = element.getElementsByTagName(tagName);
        if (nodeList.getLength() > 0) {
            return nodeList.item(0).getTextContent();
        }
        return null;
    }
}
