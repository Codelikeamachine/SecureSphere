package com.securesphere.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "dependency", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"group_id", "artifact_id", "version"})
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Dependency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false)
    private String groupId;

    @Column(name = "artifact_id", nullable = false)
    private String artifactId;

    @Column(nullable = false, length = 100)
    private String version;

    @ManyToMany
    @JoinTable(
            name = "dependency_vulnerability",
            joinColumns = @JoinColumn(name = "dependency_id"),
            inverseJoinColumns = @JoinColumn(name = "vulnerability_id")
    )
    @Builder.Default
    private Set<Vulnerability> vulnerabilities = new HashSet<>();

    public String getFullName() {
        return groupId + ":" + artifactId + ":" + version;
    }

    public String getDependencyKey() {
        return groupId + ":" + artifactId;
    }
}
