package com.securesphere.service;

import com.securesphere.dto.DependencyInputDTO;
import com.securesphere.dto.ScanResultDTO;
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
import javax.xml.XMLConstants;

@Service
public class PomScannerService {

    public List<DependencyInputDTO> extractDependencies(InputStream pomXmlStream) throws DocumentException {
        SAXReader reader = new SAXReader();
        try {
            reader.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            reader.setFeature("http://xml.org/sax/features/external-general-entities", false);
            reader.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            reader.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            reader.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            reader.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        } catch (org.xml.sax.SAXException e) {
            throw new DocumentException("Could not configure secure XML parsing", e);
        }
        reader.setEntityResolver((publicId, systemId) -> new org.xml.sax.InputSource(new java.io.StringReader("")));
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
        return dependencies.stream().map(dep -> ScanResultDTO.builder()
                .dependencyId(null)
                .groupId(dep.getGroupId())
                .artifactId(dep.getArtifactId())
                .version(dep.getVersion())
                .hasVulnerability(false)
                .vulnerabilities(List.of())
                .build()).toList();
    }

    private String getElementText(Element parent, String elementName) {
        Element element = parent.element(elementName);
        return element != null ? element.getTextTrim() : null;
    }
}
