CREATE DATABASE IF NOT EXISTS tripnest_db
    CHARACTER SET utf8mb4;

USE tripnest_db;

SELECT DATABASE();

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS destinations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    country VARCHAR(100) NOT NULL,
    description VARCHAR(500) NOT NULL,
    latitude DECIMAL(9, 6) NOT NULL,
    longitude DECIMAL(9, 6) NOT NULL,
    CONSTRAINT uq_destination_name_country UNIQUE (name, country)
);

CREATE TABLE IF NOT EXISTS trips (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    destination_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    budget DECIMAL(12, 2) NOT NULL,

    CONSTRAINT fk_trip_user
        FOREIGN KEY (user_id) REFERENCES users(id),

    CONSTRAINT fk_trip_destination
        FOREIGN KEY (destination_id) REFERENCES destinations(id),

    CONSTRAINT chk_trip_dates
        CHECK (end_date >= start_date),

    CONSTRAINT chk_trip_budget
        CHECK (budget >= 0)
);

CREATE TABLE IF NOT EXISTS itinerary_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    trip_id BIGINT NOT NULL,
    activity_date DATE NOT NULL,
    activity_time TIME,
    title VARCHAR(150) NOT NULL,
    notes VARCHAR(500),

    CONSTRAINT fk_itinerary_trip
        FOREIGN KEY (trip_id) REFERENCES trips(id)
        ON DELETE CASCADE
);

INSERT INTO destinations (name, country, description, latitude, longitude)
VALUES
    ('Jaipur', 'India',
     'Explore forts, palaces, and colourful markets in the Pink City.',
     26.912434, 75.787270),
    ('Panaji', 'India',
     'Visit riverside neighbourhoods and explore nearby Goa beaches.',
     15.490930, 73.827850),
    ('Kochi', 'India',
     'Explore Fort Kochi, waterfront streets, and historic landmarks.',
     9.931233, 76.267303);
     
SHOW TABLES;

SELECT id, name, country
FROM destinations
ORDER BY name;
