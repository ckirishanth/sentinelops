package com.krishlabs.sentinelops.seeder;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.domain.Employee;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Configuration
@Slf4j
@Profile("!prod")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final CompanyRepository companyRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (companyRepository.count() > 0) {
            log.info("Database already seeded. Skipping initial data generation.");
            return;
        }

        log.info("Seeding test data: Companies, Departments, and Employees...");

        // 1. TechCorp Solutions
        Company techCorp = createCompany(
                "TechCorp Solutions",
                "Elena Vance",
                "Berlin, Germany",
                "Software & Cloud Services",
                2015
        );

        // TechCorp -> Engineering Department
        Department engineering = createDepartment("Platform Engineering");
        techCorp.addDepartment(engineering);

        Employee engLead = createEmployee("Marcus Becker", "Principal Engineer");
        Employee dev1 = createEmployee("Sophia Chen", "Senior Backend Developer");
        Employee dev2 = createEmployee("Lukas Weber", "Site Reliability Engineer");

        engineering.addEmployee(engLead);
        engineering.addEmployee(dev1);
        engineering.addEmployee(dev2);
        engineering.assignManager(engLead);

        // TechCorp -> Product & Design Department
        Department product = createDepartment("Product & Design");
        techCorp.addDepartment(product);

        Employee productLead = createEmployee("Amira Patel", "Head of Product");
        Employee designer = createEmployee("Jan Richter", "Senior UX Designer");

        product.addEmployee(productLead);
        product.addEmployee(designer);
        product.assignManager(productLead);

        // 2. MediHealth Innovations
        Company mediHealth = createCompany(
                "MediHealth Innovations",
                "Dr. Henrik Lindqvist",
                "Munich, Germany",
                "Healthcare & Biotechnology",
                2018
        );

        // MediHealth -> R&D Department
        Department rnd = createDepartment("Bioinformatics & R&D");
        mediHealth.addDepartment(rnd);

        Employee rndLead = createEmployee("Clara Schumann", "R&D Director");
        Employee researcher = createEmployee("Felix Krause", "Data Scientist");

        rnd.addEmployee(rndLead);
        rnd.addEmployee(researcher);
        rnd.assignManager(rndLead);

        // MediHealth -> Regulatory & Compliance Department
        Department compliance = createDepartment("Regulatory Affairs");
        mediHealth.addDepartment(compliance);

        Employee complianceLead = createEmployee("Hannah Meyer", "Compliance Officer");
        compliance.addEmployee(complianceLead);
        compliance.assignManager(complianceLead);

        // 3. LogisticsPulse Global
        Company logisticsPulse = createCompany(
                "LogisticsPulse Global",
                "Tariq Al-Mansoor",
                "Hamburg, Germany",
                "Supply Chain & Freight",
                2010
        );

        Department operations = createDepartment("Supply Chain Operations");
        logisticsPulse.addDepartment(operations);

        Employee opsLead = createEmployee("Maximilian Wolf", "Operations Director");
        Employee specialist = createEmployee("Emma Fischer", "Fleet Logistics Manager");

        operations.addEmployee(opsLead);
        operations.addEmployee(specialist);
        operations.assignManager(opsLead);

        // Persist entire aggregate trees via cascading (CascadeType.ALL)
        companyRepository.saveAll(List.of(techCorp, mediHealth, logisticsPulse));

        log.info("Database seeding finished successfully.");
    }

    private Company createCompany(String name, String ceo, String hq, String industry, int foundedYear) {
        Company company = new Company();
        company.setName(name);
        company.setCeo(ceo);
        company.setHeadquarters(hq);
        company.setIndustry(industry);
        company.setFoundedYear(foundedYear);
        return company;
    }

    private Department createDepartment(String name) {
        Department department = new Department();
        department.setName(name);
        return department;
    }

    private Employee createEmployee(String name, String role) {
        Employee employee = new Employee();
        employee.setName(name);
        employee.setRole(role);
        return employee;
    }
}


