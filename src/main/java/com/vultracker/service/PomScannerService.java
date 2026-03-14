package com.vultracker.service;

import org.dom4j.Document;
import org.dom4j.DocumentException;
import org.dom4j.Element;
import org.dom4j.io.SAXReader;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Service
public class PomScannerService {

    public static class Dependency {
        public String groupId;
        public String artifactId;
        public String version;

        public Dependency(String groupId, String artifactId, String version) {
            this.groupId = groupId;
            this.artifactId = artifactId;
            this.version = version;
        }

        @Override
        public String toString() {
            return groupId + ":" + artifactId + ":" + version;
        }
    }

    public List<Dependency> extractDependencies(InputStream pomXmlStream) throws DocumentException {
        List<Dependency> dependencies = new ArrayList<>();

        SAXReader reader = new SAXReader();
        Document document = reader.read(pomXmlStream);
        Element root = document.getRootElement();

        for (Element dep : root.element("dependencies").elements("dependency")) {
            String groupId = dep.elementText("groupId");
            String artifactId = dep.elementText("artifactId");
            String version = dep.elementText("version");
            dependencies.add(new Dependency(groupId, artifactId, version));
        }

        return dependencies;
    }
}
