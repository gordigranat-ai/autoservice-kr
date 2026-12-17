CREATE TABLE app_user (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    display_name VARCHAR(160) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    password_change_required BOOLEAN NOT NULL DEFAULT TRUE,
    failed_login_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE app_user_role (
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    role VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, role)
);

CREATE TABLE refresh_session (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    replaced_by UUID,
    user_agent VARCHAR(500),
    ip_address VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL,
    last_used_at TIMESTAMPTZ
);

CREATE INDEX idx_refresh_user ON refresh_session(user_id);
CREATE INDEX idx_refresh_expires ON refresh_session(expires_at);

CREATE TABLE car (
    id UUID PRIMARY KEY,
    plate VARCHAR(50) NOT NULL UNIQUE,
    model VARCHAR(200) NOT NULL,
    production_year INTEGER,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE repair_order (
    id UUID PRIMARY KEY,
    external_id VARCHAR(100) UNIQUE,
    description VARCHAR(1000) NOT NULL,
    client_name VARCHAR(160) NOT NULL,
    client_phone VARCHAR(32),
    car_id UUID REFERENCES car(id) ON DELETE RESTRICT,
    mechanic_name VARCHAR(160) NOT NULL,
    status VARCHAR(32) NOT NULL,
    cost NUMERIC(12, 2) NOT NULL DEFAULT 0,
    urgent BOOLEAN NOT NULL DEFAULT FALSE,
    priority VARCHAR(32) NOT NULL,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    archived_at TIMESTAMPTZ,
    archived_by UUID REFERENCES app_user(id),
    created_by UUID REFERENCES app_user(id),
    updated_by UUID REFERENCES app_user(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_order_cost CHECK (cost >= 0 AND cost <= 10000000),
    CONSTRAINT chk_order_status CHECK (status IN ('NEW', 'IN_PROGRESS', 'DONE', 'CANCELLED')),
    CONSTRAINT chk_order_priority CHECK (priority IN ('NOT_APPLICABLE', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL'))
);

CREATE INDEX idx_order_external ON repair_order(external_id);
CREATE INDEX idx_order_car ON repair_order(car_id);
CREATE INDEX idx_order_status ON repair_order(status);
CREATE INDEX idx_order_archived ON repair_order(archived);
CREATE INDEX idx_order_priority ON repair_order(priority);
CREATE INDEX idx_order_client ON repair_order(client_name);

CREATE TABLE repair_order_tag (
    order_id UUID NOT NULL REFERENCES repair_order(id) ON DELETE CASCADE,
    tag VARCHAR(50) NOT NULL,
    PRIMARY KEY (order_id, tag)
);

CREATE INDEX idx_order_tag_value ON repair_order_tag(tag);

CREATE TABLE repair_order_note (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES repair_order(id) ON DELETE CASCADE,
    author_id UUID NOT NULL REFERENCES app_user(id),
    body VARCHAR(4000) NOT NULL,
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_note_order ON repair_order_note(order_id, pinned DESC, created_at DESC);

CREATE TABLE audit_event (
    id UUID PRIMARY KEY,
    actor_id UUID,
    actor_email VARCHAR(254),
    event_type VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80),
    entity_id UUID,
    summary VARCHAR(1000) NOT NULL,
    correlation_id VARCHAR(100),
    ip_address VARCHAR(64),
    user_agent VARCHAR(500),
    occurred_at TIMESTAMPTZ NOT NULL,
    details_json TEXT
);

CREATE INDEX idx_audit_occurred ON audit_event(occurred_at DESC);
CREATE INDEX idx_audit_actor ON audit_event(actor_email);
CREATE INDEX idx_audit_entity ON audit_event(entity_type, entity_id);

INSERT INTO car (id, plate, model, production_year, active, created_at, updated_at, version) VALUES
    ('11111111-1111-1111-1111-111111111101', 'А123ВС77', 'Toyota Camry', 2018, TRUE, NOW(), NOW(), 0),
    ('11111111-1111-1111-1111-111111111102', 'Е789КМ77', 'Kia Rio', 2019, TRUE, NOW(), NOW(), 0),
    ('11111111-1111-1111-1111-111111111103', 'К234НО750', 'Hyundai Solaris', 2017, TRUE, NOW(), NOW(), 0),
    ('11111111-1111-1111-1111-111111111104', 'Н890ТУ197', 'Skoda Octavia', 2016, TRUE, NOW(), NOW(), 0),
    ('11111111-1111-1111-1111-111111111105', 'О111ХХ777', 'BMW X5', 2022, TRUE, NOW(), NOW(), 0);

INSERT INTO repair_order
    (id, external_id, description, client_name, client_phone, car_id, mechanic_name,
     status, cost, urgent, priority, archived, created_at, updated_at, version)
VALUES
    ('22222222-2222-2222-2222-222222222201', 'ЗН-0001', 'Плановое ТО-60: замена масла и фильтров',
     'Иванов Иван Петрович', '+7-916-123-45-01', '11111111-1111-1111-1111-111111111101',
     'Королёв Андрей Михайлович', 'DONE', 14500.00, FALSE, 'NOT_APPLICABLE', FALSE,
     NOW() - INTERVAL '30 days', NOW() - INTERVAL '30 days', 0),
    ('22222222-2222-2222-2222-222222222202', 'ЗН-0002', 'Замена передних амортизаторов',
     'Петрова Анна Сергеевна', '+7-916-123-45-02', '11111111-1111-1111-1111-111111111102',
     'Белов Игорь Станиславович', 'DONE', 23800.00, FALSE, 'NOT_APPLICABLE', FALSE,
     NOW() - INTERVAL '25 days', NOW() - INTERVAL '25 days', 0),
    ('22222222-2222-2222-2222-222222222203', 'ЗН-0003', 'Диагностика и замена генератора',
     'Сидоров Алексей Викторович', '+7-916-123-45-03', '11111111-1111-1111-1111-111111111103',
     'Тихонов Павел Юрьевич', 'IN_PROGRESS', 31200.00, TRUE, 'HIGH', FALSE,
     NOW() - INTERVAL '10 days', NOW() - INTERVAL '2 days', 2),
    ('22222222-2222-2222-2222-222222222204', 'ЗН-0004', 'Ремонт двигателя после перегрева',
     'Кузнецова Мария Олеговна', '+7-916-123-45-04', '11111111-1111-1111-1111-111111111104',
     'Королёв Андрей Михайлович', 'NEW', 78000.00, TRUE, 'CRITICAL', FALSE,
     NOW() - INTERVAL '3 days', NOW() - INTERVAL '3 days', 0),
    ('22222222-2222-2222-2222-222222222205', 'ЗН-0005', 'Полировка кузова',
     'Смирнов Дмитрий Андреевич', '+7-916-123-45-05', '11111111-1111-1111-1111-111111111105',
     'Григорьев Максим Олегович', 'CANCELLED', 0.00, FALSE, 'NOT_APPLICABLE', FALSE,
     NOW() - INTERVAL '20 days', NOW() - INTERVAL '18 days', 1),
    ('22222222-2222-2222-2222-222222222206', 'ЗН-0006', 'Замена тормозных колодок',
     'Волкова Елена Игоревна', '+7-916-123-45-06', '11111111-1111-1111-1111-111111111101',
     'Белов Игорь Станиславович', 'NEW', 8500.00, FALSE, 'MEDIUM', FALSE,
     NOW() - INTERVAL '2 days', NOW() - INTERVAL '2 days', 0),
    ('22222222-2222-2222-2222-222222222207', 'ЗН-0007', 'Замена сцепления',
     'Морозов Сергей Николаевич', '+7-916-123-45-07', '11111111-1111-1111-1111-111111111102',
     'Тихонов Павел Юрьевич', 'IN_PROGRESS', 29000.00, FALSE, 'HIGH', FALSE,
     NOW() - INTERVAL '7 days', NOW() - INTERVAL '1 day', 1),
    ('22222222-2222-2222-2222-222222222208', 'ЗН-0008', 'Установка сигнализации',
     'Новикова Ольга Павловна', '+7-916-123-45-08', '11111111-1111-1111-1111-111111111103',
     'Григорьев Максим Олегович', 'DONE', 19000.00, FALSE, 'NOT_APPLICABLE', FALSE,
     NOW() - INTERVAL '15 days', NOW() - INTERVAL '14 days', 1),
    ('22222222-2222-2222-2222-222222222209', 'ЗН-0009', 'Ремонт бампера после ДТП',
     'Иванов Иван Петрович', '+7-916-123-45-01', '11111111-1111-1111-1111-111111111104',
     'Григорьев Максим Олегович', 'CANCELLED', 0.00, FALSE, 'NOT_APPLICABLE', TRUE,
     NOW() - INTERVAL '40 days', NOW() - INTERVAL '35 days', 1),
    ('22222222-2222-2222-2222-222222222210', 'ЗН-0010', 'Плановое ТО и подготовка к зиме',
     'Петрова Анна Сергеевна', '+7-916-123-45-02', '11111111-1111-1111-1111-111111111105',
     'Белов Игорь Станиславович', 'NEW', 0.00, FALSE, 'MEDIUM', FALSE,
     NOW() - INTERVAL '1 day', NOW() - INTERVAL '1 day', 0);
