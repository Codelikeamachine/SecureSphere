package com.vultracker.service;

import com.vultracker.dto.DependencyInputDTO;
import com.vultracker.dto.ScanResultDTO;
import org.dom4j.Document;
import org.dom4j.DocumentException;
import org.dom4j.Element;
import org.dom4j.Node;
import org.dom4j.io.SAXReader;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Service
public class PomScannerService {

    public List<DependencyInputDTO> extractDependencies(InputStream pomXmlStream) throws DocumentException {
        SAXReader reader = new SAXReader();
        Document document = reader.read(pomXmlStream);
        List<Node> dependencyNodes = document.selectNodes("//*[local-name()='dependency']");

        List<DependencyInputDTO> dependencies = new ArrayList<>();
        for (Node dependencyNode : dependencyNodes) {
            Element dependencyElement = (Element) dependencyNode;

            String groupId = getElementText(dependencyElement, "groupId");
            String artifactId = getElementText(dependencyElement, "artifactId");
            String version = getElementText(dependencyElement, "version");

            if (StringUtils.hasText(groupId) && StringUtils.hasText(artifactId) && StringUtils.hasText(version)) {
                dependencies.add(DependencyInputDTO.builder()
                        .groupId(groupId.trim())
                        .artifactId(artifactId.trim())
                        .version(version.trim())
                        .build());
            }
        }

        return dependencies;
    }

    public List<ScanResultDTO> scanDependencies(List<DependencyInputDTO> dependencies) {
        // This is a simplified implementation that returns mock results
        // In a real application, you would check against a vulnerability database
        return dependencies.stream().map(dep -> ScanResultDTO.builder()
                .dependencyId(0L) // Mock ID
                .groupId(dep.getGroupId())
                .artifactId(dep.getArtifactId())
                .version(dep.getVersion())
                .hasVulnerability(false) // Mock: no vulnerabilities found
                .vulnerabilities(List.of())
                .build()).toList();
    }

    private String getElementText(Element parent, String elementName) {
        Element element = parent.element(elementName);
        return element != null ? element.getTextTrim() : null;
    }
}
