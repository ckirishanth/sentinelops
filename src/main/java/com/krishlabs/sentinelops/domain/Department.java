package com.krishlabs.sentinelops.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "departments")
@Getter
@Setter
@NoArgsConstructor
public class Department extends BaseEntity{

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private Employee manager;

    @OneToMany(
            mappedBy = "department",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<Employee> employees = new ArrayList<>();

    public void addEmployee(Employee employee) {
        employees.add(employee);
        employee.setDepartment(this);
    }

    public void removeEmployee(Employee employee) {
        if (this.manager != null && this.manager.equals(employee)) {
            this.manager = null;
        }
        employees.remove(employee);
        employee.setDepartment(null);
    }

    public void assignManager(Employee employee) {
        if (employee == null) {
            this.manager = null;
            return;
        }

        // Check direct object reference equality first, then fallback to entity equality if persisted
        if (employee.getDepartment() != this && !this.equals(employee.getDepartment())) {
            throw new IllegalArgumentException("Manager must belong to the department");
        }

        this.manager = employee;
    }


}
