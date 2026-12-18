package com.novastack.promptpulse.model;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import jakarta.persistence.*;

@Entity
@Table(name = "engineers")
public class Engineer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false)
    private String fullName;
    private String team;

    @Column(name = "monthly_token_limit")
    private Long monthlyTokenLimit;

    private boolean active;

    @OneToMany(mappedBy = "engineer")
    private List<UsageLog> usageLogs = new ArrayList<>();

    @ManyToMany
    @JoinTable(
        name = "engineer_models",
        joinColumns = @JoinColumn(name = "engineer_id"),
        inverseJoinColumns = @JoinColumn(name = "model_id")
    )
    private Set<LlmModel> models = new HashSet<>();

    public Engineer() {
    }

    public Engineer(String fullName, String team, Long monthlyTokenLimit, boolean active) {
        this.fullName = fullName;
        this.team = team;
        this.monthlyTokenLimit = monthlyTokenLimit;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getTeam() {
        return team;
    }

    public void setTeam(String team) {
        this.team = team;
    }

    public Long getMonthlyTokenLimit() {
        return monthlyTokenLimit;
    }

    public void setMonthlyTokenLimit(Long monthlyTokenLimit) {
        this.monthlyTokenLimit = monthlyTokenLimit;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<UsageLog> getUsageLogs() {
        return usageLogs;
    }

    public void setUsageLogs(List<UsageLog> usageLogs) {
        this.usageLogs = usageLogs;
    }

    public Set<LlmModel> getModels() {
        return models;
    }

    public void setModels(Set<LlmModel> models) {
        this.models = models;
    }
}
