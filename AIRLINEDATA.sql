-- ENSF 480 | Flight booking database | MySQL 8.0.16+
-- Running this script deletes all existing AIRLINEDATA data and reloads the sample data.
DROP DATABASE IF EXISTS AIRLINEDATA;
CREATE DATABASE AIRLINEDATA;
USE AIRLINEDATA;

-- -----------------------------------------------------------------------
-- Each row identifies an airport by its three-letter code, name, and city.
-- Routes use the codes to identify where flights start and end.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS airport;
CREATE TABLE airport (
    code          CHAR(3)       PRIMARY KEY,
    city          VARCHAR(80)   NOT NULL,
    airport_name  VARCHAR(120)  NOT NULL
);

-- -----------------------------------------------------------------------
-- Each row is one user's account. It stores their name, date of birth,
-- login details, role, and whether the account is active.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS person;
CREATE TABLE person (
    account_id      INT                               PRIMARY KEY AUTO_INCREMENT,
    login_name      VARCHAR(80)                       NOT NULL UNIQUE,
    given_name      VARCHAR(60)                       NOT NULL,
    family_name     VARCHAR(60)                       NOT NULL,
    birth_date      DATE,
    login_password  VARCHAR(20)                       NOT NULL,
    role_name       ENUM('CUSTOMER','AGENT','ADMIN')  NOT NULL,
    account_status  ENUM('ACTIVE','INACTIVE')         NOT NULL DEFAULT 'ACTIVE'
);

-- -----------------------------------------------------------------------
-- Each row adds an email_address address and monthly news preference to a person's
-- account. The customer_account_id matches that person's account_id.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS customer;
CREATE TABLE customer (
    customer_account_id  INT           PRIMARY KEY,
    email_address        VARCHAR(150)  NOT NULL UNIQUE,
    receives_news        BOOLEAN       NOT NULL DEFAULT TRUE,

    FOREIGN KEY (customer_account_id) REFERENCES person(account_id)
);

-- -----------------------------------------------------------------------
-- Each row identifies a flight agent. The agent_account_id links to the person
-- account that holds the agent's name and login details.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS agent;
CREATE TABLE agent (
    agent_account_id  INT  PRIMARY KEY,

    FOREIGN KEY (agent_account_id) REFERENCES person(account_id)
);

-- -----------------------------------------------------------------------
-- Each row pairs one agent with one customer they are assigned to help.
-- An agent can appear in several rows when they manage several customers.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS agent_customer;
CREATE TABLE agent_customer (
    agent_account_id     INT  NOT NULL,
    customer_account_id  INT  NOT NULL,

    PRIMARY KEY (agent_account_id, customer_account_id),
    FOREIGN KEY (agent_account_id) REFERENCES agent(agent_account_id),
    FOREIGN KEY (customer_account_id) REFERENCES customer(customer_account_id)
);

-- -----------------------------------------------------------------------
-- Each row stores an airline's two-letter code and name. Airplanes use the
-- code to identify the airline they belong to.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS airline;
CREATE TABLE airline (
    carrier_code  CHAR(2)       PRIMARY KEY,
    carrier_name  VARCHAR(100)  NOT NULL
);

-- -----------------------------------------------------------------------
-- Each row describes one airplane by its tail number, model, and airline.
-- Flights use the tail number to identify their assigned airplane.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS airplane;
CREATE TABLE airplane (
    tail_number   VARCHAR(12)  PRIMARY KEY,
    carrier_code  CHAR(2)      NOT NULL,
    model_name    VARCHAR(80)  NOT NULL,

    FOREIGN KEY (carrier_code) REFERENCES airline(carrier_code)
);

-- -----------------------------------------------------------------------
-- Each row connects an origin airport to a destination airport in one
-- direction. The return trip uses a separate route.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS route;
CREATE TABLE route (
    origin       CHAR(3)  NOT NULL,
    destination  CHAR(3)  NOT NULL,

    PRIMARY KEY (origin,destination),
    FOREIGN KEY (origin) REFERENCES airport(code),
    FOREIGN KEY (destination) REFERENCES airport(code),
    CHECK (origin<>destination)
);

-- -----------------------------------------------------------------------
-- Each row defines a discount code, the percentage it takes off the fare,
-- its valid dates, and the message the GUI can show in the monthly news.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS promotion;
CREATE TABLE promotion (
    offer_code    VARCHAR(24)   PRIMARY KEY,
    percent_off   DECIMAL(5,2)  NOT NULL CHECK (percent_off>0 AND percent_off<=100),
    news_message  VARCHAR(255)  NOT NULL,
    starts_on     DATE          NOT NULL,
    ends_on       DATE          NOT NULL,

    CHECK (ends_on>=starts_on)
);

-- -----------------------------------------------------------------------
-- Each row represents one flight on a route, with its flight number,
-- airplane, departure and arrival times (UTC), fare (CAD), and schedule status.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS flight;
CREATE TABLE flight (
    scheduled_flight_id  INT           PRIMARY KEY AUTO_INCREMENT,
    flight_designator    VARCHAR(10)   NOT NULL,
    tail_number          VARCHAR(12)   NOT NULL,
    origin               CHAR(3)       NOT NULL,
    destination          CHAR(3)       NOT NULL,
    leaves_at            DATETIME      NOT NULL,
    lands_at             DATETIME      NOT NULL,
    fare                 DECIMAL(9,2)  NOT NULL CHECK (fare >= 0),
    seat_capacity        INT           NOT NULL CHECK (seat_capacity > 0),
    scheduled            BOOLEAN       NOT NULL DEFAULT TRUE,

    FOREIGN KEY (tail_number) REFERENCES airplane(tail_number),
    FOREIGN KEY (origin) REFERENCES airport(code),
    FOREIGN KEY (destination) REFERENCES airport(code),
    FOREIGN KEY (origin,destination) REFERENCES route(origin,destination),
    UNIQUE (flight_designator, leaves_at),
    CHECK (origin <> destination),
    CHECK (lands_at > leaves_at)
);


-- -----------------------------------------------------------------------
-- Each row reserves one seat on a flight for one customer. It records who
-- made the booking, the fare, any promo code, and the booking and cancellation times.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS booking;
CREATE TABLE booking (
    reservation_id       INT           PRIMARY KEY AUTO_INCREMENT,
    customer_account_id  INT           NOT NULL,
    scheduled_flight_id  INT           NOT NULL,
    assigned_seat        INT           NOT NULL CHECK (assigned_seat > 0),
    booked_fare          DECIMAL(9,2)  NOT NULL CHECK (booked_fare >= 0),
    created_by           INT           NOT NULL,
    offer_code           VARCHAR(24),
    booked_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cancelled_at         DATETIME      NULL,
    -- MySQL permits multiple NULLs in a unique index. Cancellation releases the seat.
    occupied_seat        INT           GENERATED ALWAYS AS
      (CASE WHEN cancelled_at IS NULL THEN assigned_seat ELSE NULL END) STORED,

    FOREIGN KEY (created_by) REFERENCES person(account_id),
    FOREIGN KEY (offer_code) REFERENCES promotion(offer_code),
    FOREIGN KEY (customer_account_id) REFERENCES customer(customer_account_id),
    FOREIGN KEY (scheduled_flight_id) REFERENCES flight(scheduled_flight_id),
    UNIQUE (scheduled_flight_id, occupied_seat)
);

-- -----------------------------------------------------------------------
-- Each row records one simulated payment attempt for a booking, including
-- the amount, time, and whether it was approved or declined.
-- -----------------------------------------------------------------------
DROP TABLE IF EXISTS payment;
CREATE TABLE payment (
    trial_id          INT           PRIMARY KEY AUTO_INCREMENT,
    reservation_id    INT           NOT NULL,
    outcome           VARCHAR(10)   NOT NULL CHECK (outcome IN ('APPROVED','DECLINED')),
    amount            DECIMAL(9,2)  NOT NULL CHECK (amount>=0),
    tried_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_reservation  INT           GENERATED ALWAYS AS
      (CASE WHEN outcome = 'APPROVED' THEN reservation_id ELSE NULL END) STORED,

    FOREIGN KEY (reservation_id) REFERENCES booking(reservation_id),
    UNIQUE (paid_reservation)
);

USE AIRLINEDATA;
-- One reusable itinerary per customer. Saving again updates that customer's template.
CREATE TABLE IF NOT EXISTS customer_trip_template (
    customer_account_id INT PRIMARY KEY,
    origin CHAR(3) NOT NULL,
    destination CHAR(3) NOT NULL,
    leaves_at DATETIME NOT NULL,
    lands_at DATETIME NOT NULL,
    assigned_seat INT NOT NULL,
    phone VARCHAR(32) NOT NULL DEFAULT '',
    receives_news BOOLEAN NOT NULL,
    FOREIGN KEY (customer_account_id) REFERENCES customer(customer_account_id)
);


-- Sample data
START TRANSACTION;
INSERT INTO airport
VALUES
    ('YHZ', 'Halifax',     'Halifax Stanfield International'),
    ('YYT', 'St. John''s', 'St. John''s International'),
    ('YQM', 'Moncton',     'Greater Moncton International');

INSERT INTO airline
VALUES
    ('TC', 'Tidal Coast Air'),
    ('BA', 'Bayline Air');

INSERT INTO airplane
VALUES
    ('C-FTCA', 'TC', 'Dash 8'),
    ('C-GBLA', 'BA', 'ATR 42');

INSERT INTO route
VALUES
    ('YHZ', 'YYT'),
    ('YYT', 'YHZ'),
    ('YQM', 'YHZ');

INSERT INTO promotion
VALUES
    ('COAST15', 15, 'Save 15 percent on coastal flights.', '2026-11-01', '2027-04-30');

-- Fictional accounts for the classroom demo.
INSERT INTO person (
    account_id, login_name, given_name, family_name,
    login_password, role_name
)
VALUES
    (11, 'iris.lane', 'Iris', 'Lane', 'Harbour11!',  'CUSTOMER'),
    (12, 'eli.roy',   'Eli',  'Roy',  'Ferry12!',    'CUSTOMER'),
    (21, 'tess.ward', 'Tess', 'Ward', 'Counter21!',  'AGENT'),
    (31, 'omar.bell', 'Omar', 'Bell', 'Schedule31!', 'ADMIN');

INSERT INTO customer (customer_account_id, email_address, receives_news)
VALUES
    (11, 'iris.lane@example.org', TRUE),
    (12, 'eli.roy@example.org',   FALSE);

INSERT INTO agent
VALUES
    (21);

INSERT INTO agent_customer
VALUES
    (21, 11),
    (21, 12);

INSERT INTO flight (
    scheduled_flight_id, tail_number, flight_designator, origin,
    destination, leaves_at, lands_at, fare, seat_capacity
)
VALUES
    (41, 'C-FTCA', 'TC410', 'YHZ', 'YYT', '2027-02-08 13:00', '2027-02-08 14:45', 200.00, 24),
    (42, 'C-FTCA', 'TC411', 'YYT', 'YHZ', '2027-02-08 16:00', '2027-02-08 17:50', 225.00, 24),
    (43, 'C-GBLA', 'BA730', 'YQM', 'YHZ', '2027-02-09 11:00', '2027-02-09 11:50', 115.00, 18);

INSERT INTO booking (
    reservation_id, customer_account_id, scheduled_flight_id, assigned_seat,
    booked_fare, created_by, offer_code
)
VALUES
    (51, 11, 41, 7, 170.00, 11, 'COAST15'),
    (52, 12, 43, 4, 115.00, 21, NULL);

INSERT INTO payment (reservation_id, outcome, amount)
VALUES
    (51, 'APPROVED', 170.00),
    (52, 'DECLINED', 115.00),
    (52, 'APPROVED', 115.00);

COMMIT;

-- Example flight search. Java can filter by route, departure date, and airline.
SELECT f.flight_designator, f.origin, f.destination, a.carrier_code, f.leaves_at,
       f.lands_at, f.fare, f.seat_capacity - COUNT(b.reservation_id) AS seats_remaining
FROM flight f
JOIN airplane a ON a.tail_number = f.tail_number
LEFT JOIN booking b ON b.scheduled_flight_id = f.scheduled_flight_id AND b.cancelled_at IS NULL
WHERE f.scheduled = TRUE
GROUP BY f.scheduled_flight_id, a.carrier_code;

-- useful query to run in separate file just in case to see the reservations and status if paid or not
-- USE AIRLINEDATA;
/*SELECT
    b.reservation_id,
    p.login_name AS customer,
    f.flight_designator AS flight,
    f.origin,
    f.destination,
    b.assigned_seat AS seat,
    b.booked_fare AS fare_cad,
    CASE
        WHEN b.cancelled_at IS NOT NULL THEN 'Cancelled'
        WHEN pay.paid_reservation IS NOT NULL THEN 'Paid'
        ELSE 'Unpaid'
    END AS status
FROM AIRLINEDATA.booking AS b
JOIN AIRLINEDATA.person AS p
    ON p.account_id = b.customer_account_id
JOIN AIRLINEDATA.flight AS f
    ON f.scheduled_flight_id = b.scheduled_flight_id
LEFT JOIN AIRLINEDATA.payment AS pay
    ON pay.paid_reservation = b.reservation_id
ORDER BY b.reservation_id DESC;

*/


