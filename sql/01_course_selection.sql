-- 在已初始化的 student_manager 库执行一次。沿用 course 目录，旧 score 表保持原样。
-- 若已有重名课程，先核对 SELECT name, COUNT(*) FROM course GROUP BY name HAVING COUNT(*) > 1。
ALTER TABLE course ADD CONSTRAINT uq_course_name UNIQUE (name);

CREATE TABLE course_section (
    id INT PRIMARY KEY AUTO_INCREMENT,
    course_id INT NOT NULL,
    term VARCHAR(16) NOT NULL,
    teacher_id VARCHAR(50) NOT NULL,
    capacity INT NOT NULL CHECK (capacity BETWEEN 1 AND 1000),
    is_open BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_section_owner UNIQUE (teacher_id, term, course_id),
    CONSTRAINT uq_section_identity UNIQUE (id, course_id, term),
    CONSTRAINT fk_section_course FOREIGN KEY (course_id) REFERENCES course(id),
    CONSTRAINT fk_section_teacher FOREIGN KEY (teacher_id) REFERENCES teacher(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE course_enrollment (
    section_id INT NOT NULL,
    course_id INT NOT NULL,
    term VARCHAR(16) NOT NULL,
    student_id VARCHAR(50) NOT NULL,
    grade INT DEFAULT NULL CHECK (grade IS NULL OR grade BETWEEN 0 AND 100),
    enrolled_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (section_id, student_id),
    CONSTRAINT uq_student_course_term UNIQUE (student_id, course_id, term),
    CONSTRAINT fk_enrollment_section FOREIGN KEY (section_id, course_id, term)
        REFERENCES course_section(id, course_id, term),
    CONSTRAINT fk_enrollment_student FOREIGN KEY (student_id) REFERENCES student(id)
        ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
