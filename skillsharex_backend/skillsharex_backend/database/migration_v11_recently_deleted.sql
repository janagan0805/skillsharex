-- SkillShareX Migration v11: Per-user soft-deleted courses (Recently Deleted)
-- Safe additive migration. Never deletes shared courses or affects other users.

CREATE TABLE IF NOT EXISTS user_deleted_courses (
    id INT AUTO_INCREMENT PRIMARY KEY,
    user_id INT NOT NULL,
    course_id INT NOT NULL,
    course_type ENUM('enrolled', 'created') NOT NULL,
    deleted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    permanently_deleted_at DATETIME NULL DEFAULT NULL,
    UNIQUE KEY uq_udc_user_course_type (user_id, course_id, course_type),
    INDEX idx_udc_user_active (user_id, permanently_deleted_at, deleted_at),
    CONSTRAINT fk_udc_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_udc_course
        FOREIGN KEY (course_id) REFERENCES courses(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
