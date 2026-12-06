# BookNest — Library Management System

A 3-tier Java and MySQL-backed Library Management System built using Object-Oriented Programming (OOP) principles and JDBC persistence.

## Features
- **Book & Member Management:** Add books with copy counts and register library members with duplicate-ID validation.
- **Overloaded Search Engine:** Search catalog records by exact Book ID or partial Title keyword.
- **Circulation & Borrowing Limits:** Enforces a maximum limit of 3 active borrowed books per member and validates stock availability.
- **Automated Fine Calculation:** Applies a 7-day grace period and automatically calculates overdue fines at Rs. 2/day.
- **ACID Transaction Persistence:** Uses MySQL JDBC with `PreparedStatement` and explicit transaction commits/rollbacks to keep inventory and issue logs synchronized.

## Tech Stack
- **Language:** Java (JDK)
- **Database:** MySQL 8.0+
- **Connectivity:** JDBC (`mysql-connector-j`)

## Database Setup & Execution
1. Open **MySQL Workbench** and execute the `schema.sql` script to create the `booknest` database and tables (`books`, `members`, `issued_books`).
2. Download **MySQL Connector/J** (`Platform Independent` ZIP) and place the `.jar` file inside `src/` as `mysql-connector.jar`.
3. Open `src/Library.java` and update `DB_PASS` with your local MySQL root password.
4. Open Command Prompt inside the `src` directory, compile, and run:
   ```bash
   javac *.java
   java -cp ".;mysql-connector.jar" LibraryApp

## Author
**Sufriya Hussain R**
