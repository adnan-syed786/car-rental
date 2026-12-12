CREATE DATABASE IF NOT EXISTS car_rental_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE car_rental_db;
SET time_zone = '+05:30';

CREATE TABLE cars (
    car_id INT PRIMARY KEY AUTO_INCREMENT,
    reg_no VARCHAR(20) NOT NULL UNIQUE,
    brand VARCHAR(50) NOT NULL,
    model VARCHAR(60) NOT NULL,
    category ENUM('HATCHBACK','SEDAN','SUV','LUXURY') NOT NULL,
    fuel_type ENUM('PETROL','DIESEL','ELECTRIC','HYBRID') NOT NULL,
    transmission ENUM('MANUAL','AUTOMATIC') NOT NULL,
    seats TINYINT NOT NULL,
    year SMALLINT NOT NULL,
    price_per_day DECIMAL(12,2) NOT NULL,
    status ENUM('AVAILABLE','RENTED','MAINTENANCE') NOT NULL DEFAULT 'AVAILABLE',
    CONSTRAINT ck_car_seats CHECK (seats BETWEEN 1 AND 20),
    CONSTRAINT ck_car_year CHECK (year BETWEEN 1900 AND 2100),
    CONSTRAINT ck_car_price CHECK (price_per_day > 0),
    INDEX ix_car_search (status, category, fuel_type, transmission)
) ENGINE=InnoDB;

CREATE TABLE customers (
    customer_id INT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    phone VARCHAR(16) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    license_no VARCHAR(30) NOT NULL UNIQUE,
    city VARCHAR(80) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE rentals (
    rental_id INT PRIMARY KEY AUTO_INCREMENT,
    car_id INT NOT NULL,
    customer_id INT NOT NULL,
    rent_date DATE NOT NULL,
    expected_return_date DATE NOT NULL,
    actual_return_date DATE,
    base_cost DECIMAL(12,2) NOT NULL,
    late_fee DECIMAL(12,2) NOT NULL DEFAULT 0,
    total_cost DECIMAL(12,2) NOT NULL,
    status ENUM('ACTIVE','RETURNED','CANCELLED') NOT NULL,
    CONSTRAINT fk_rental_car FOREIGN KEY (car_id) REFERENCES cars(car_id) ON DELETE RESTRICT,
    CONSTRAINT fk_rental_customer FOREIGN KEY (customer_id) REFERENCES customers(customer_id) ON DELETE RESTRICT,
    CONSTRAINT ck_rental_dates CHECK (expected_return_date > rent_date),
    CONSTRAINT ck_actual_date CHECK (actual_return_date IS NULL OR actual_return_date >= rent_date),
    CONSTRAINT ck_return_status CHECK ((status = 'RETURNED' AND actual_return_date IS NOT NULL)
        OR (status IN ('ACTIVE','CANCELLED') AND actual_return_date IS NULL)),
    CONSTRAINT ck_rental_money CHECK (base_cost > 0 AND late_fee >= 0 AND total_cost = base_cost + late_fee),
    INDEX ix_rental_due (status, expected_return_date),
    INDEX ix_rental_customer (customer_id, rent_date)
) ENGINE=InnoDB;

CREATE TABLE payments (
    payment_id INT PRIMARY KEY AUTO_INCREMENT,
    rental_id INT NOT NULL,
    amount DECIMAL(12,2) NOT NULL,
    payment_method ENUM('CASH','UPI','CARD') NOT NULL,
    payment_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    payment_status ENUM('PAID','PENDING','REFUNDED') NOT NULL,
    CONSTRAINT fk_payment_rental FOREIGN KEY (rental_id) REFERENCES rentals(rental_id) ON DELETE RESTRICT,
    CONSTRAINT ck_payment_amount CHECK (amount > 0),
    INDEX ix_payment_revenue (payment_status, rental_id)
) ENGINE=InnoDB;

START TRANSACTION;
INSERT INTO cars (reg_no,brand,model,category,fuel_type,transmission,seats,year,price_per_day,status) VALUES
('MH02AB1234','Maruti Suzuki','Swift','HATCHBACK','PETROL','MANUAL',5,2024,1800,'RENTED'),
('MH12CD5678','Hyundai','i20','HATCHBACK','PETROL','AUTOMATIC',5,2024,2200,'AVAILABLE'),
('KA01EF2345','Honda','City','SEDAN','PETROL','AUTOMATIC',5,2023,3000,'AVAILABLE'),
('DL01GH6789','Skoda','Slavia','SEDAN','PETROL','MANUAL',5,2024,3200,'AVAILABLE'),
('MH14JK3456','Hyundai','Creta','SUV','DIESEL','MANUAL',5,2024,3800,'AVAILABLE'),
('KA03LM7890','Mahindra','XUV700','SUV','DIESEL','AUTOMATIC',7,2025,5500,'RENTED'),
('DL08NP4567','Toyota','Fortuner','SUV','DIESEL','AUTOMATIC',7,2024,7500,'AVAILABLE'),
('MH01QR8901','Tata','Nexon EV','SUV','ELECTRIC','AUTOMATIC',5,2025,4200,'AVAILABLE'),
('TN09ST5678','Kia','Seltos','SUV','PETROL','MANUAL',5,2024,4000,'MAINTENANCE'),
('KA05UV9012','Toyota','Innova Hycross','SUV','HYBRID','AUTOMATIC',7,2025,6000,'AVAILABLE'),
('MH02WX6789','BMW','3 Series','LUXURY','PETROL','AUTOMATIC',5,2024,12000,'AVAILABLE'),
('DL02YZ1234','Mercedes-Benz','C-Class','LUXURY','DIESEL','AUTOMATIC',5,2025,14000,'AVAILABLE');

INSERT INTO customers (name,phone,email,license_no,city) VALUES
('Aarav Sharma','9876500001','aarav@example.com','MH0120210012345','Mumbai'),
('Diya Patel','9876500002','diya@example.com','GJ0120200023456','Ahmedabad'),
('Kabir Rao','9876500003','kabir@example.com','KA0120190034567','Bengaluru'),
('Meera Iyer','9876500004','meera@example.com','TN0920220045678','Chennai'),
('Rohan Singh','9876500005','rohan@example.com','DL0120180056789','New Delhi');

INSERT INTO rentals (car_id,customer_id,rent_date,expected_return_date,actual_return_date,base_cost,late_fee,total_cost,status) VALUES
(1,1,DATE_SUB(CURRENT_DATE,INTERVAL 2 DAY),DATE_ADD(CURRENT_DATE,INTERVAL 1 DAY),NULL,5400,0,5400,'ACTIVE'),
(6,2,DATE_SUB(CURRENT_DATE,INTERVAL 5 DAY),DATE_SUB(CURRENT_DATE,INTERVAL 2 DAY),NULL,16500,0,16500,'ACTIVE'),
(3,3,DATE_SUB(CURRENT_DATE,INTERVAL 12 DAY),DATE_SUB(CURRENT_DATE,INTERVAL 9 DAY),DATE_SUB(CURRENT_DATE,INTERVAL 8 DAY),9000,4500,13500,'RETURNED'),
(11,4,DATE_SUB(CURRENT_DATE,INTERVAL 7 DAY),DATE_SUB(CURRENT_DATE,INTERVAL 5 DAY),DATE_SUB(CURRENT_DATE,INTERVAL 5 DAY),24000,0,24000,'RETURNED');

INSERT INTO payments (rental_id,amount,payment_method,payment_status) VALUES
(1,5400,'UPI','PAID'),(2,16500,'CARD','PAID'),(3,9000,'CASH','PAID'),
(3,4500,'UPI','PAID'),(4,24000,'CARD','PAID');
COMMIT;
