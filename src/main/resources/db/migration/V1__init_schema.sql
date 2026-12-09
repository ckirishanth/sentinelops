-- 1. Companies Table
CREATE TABLE companies (
                           id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           version BIGINT NOT NULL DEFAULT 0,
                           name VARCHAR(255) NOT NULL,
                           ceo VARCHAR(255) NOT NULL,
                           headquarters VARCHAR(255) NOT NULL,
                           industry VARCHAR(255) NOT NULL,
                           founded_year INTEGER NOT NULL,
                           created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_companies_name ON companies(name);

-- 2. Departments Table
CREATE TABLE departments (
                             id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                             version BIGINT NOT NULL DEFAULT 0,
                             name VARCHAR(255) NOT NULL,
                             company_id BIGINT NOT NULL,
                             manager_id BIGINT,
                             created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             CONSTRAINT fk_departments_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX idx_departments_company_id ON departments(company_id);

-- 3. Employees Table
CREATE TABLE employees (
                           id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           version BIGINT NOT NULL DEFAULT 0,
                           name VARCHAR(255) NOT NULL,
                           role VARCHAR(255) NOT NULL,
                           department_id BIGINT NOT NULL,
                           created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           CONSTRAINT fk_employees_department FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE
);

CREATE INDEX idx_employees_department_id ON employees(department_id);

-- 4. Circular Foreign Key: Department Manager
ALTER TABLE departments
    ADD CONSTRAINT fk_departments_manager
        FOREIGN KEY (manager_id)
            REFERENCES employees(id)
            ON DELETE SET NULL
            DEFERRABLE INITIALLY DEFERRED;

CREATE INDEX idx_departments_manager_id ON departments(manager_id);