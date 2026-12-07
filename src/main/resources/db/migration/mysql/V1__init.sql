CREATE TABLE app_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE eventcraft_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    type VARCHAR(50) NOT NULL,
    event_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    participants INT NOT NULL,
    notes VARCHAR(2000),
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    promo_text LONGTEXT,
    user_id BIGINT,
    CONSTRAINT fk_event_user FOREIGN KEY (user_id) REFERENCES app_user(id) ON DELETE CASCADE
);

CREATE TABLE rundown_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT NOT NULL,
    start_time VARCHAR(5) NOT NULL,
    end_time VARCHAR(5) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    pic VARCHAR(100),
    FOREIGN KEY (event_id) REFERENCES eventcraft_event(id) ON DELETE CASCADE
);

CREATE TABLE checklist_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT NOT NULL,
    title VARCHAR(300) NOT NULL,
    category VARCHAR(50),
    deadline VARCHAR(20),
    done BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY (event_id) REFERENCES eventcraft_event(id) ON DELETE CASCADE
);
