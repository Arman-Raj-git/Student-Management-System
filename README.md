# Student Management System

A full-stack web app to manage student records.

## Features
- Add, view, edit, delete and search students
- REST API (GET, POST, PUT, DELETE)
- Input validation and prepared statements (protects against SQL injection)

## Tech stack
| Layer    | Technology |
|----------|------------|
| Frontend | HTML, CSS, JavaScript |
| Backend  | Java 17+ (built-in HttpServer), JDBC |
| Database | SQLite (SQL) |

## Folders
- `frontend/` web page
- `backend/` Java server and API
- `database/` SQL table definition
- `lib/` SQLite JDBC driver

## Run
Install JDK 17 or newer. If `lib/sqlite-jdbc.jar` is missing, download it:

    curl -L -o lib/sqlite-jdbc.jar https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.42.0.0/sqlite-jdbc-3.42.0.0.jar

Then, from the project folder:

    java -cp lib/sqlite-jdbc.jar backend/StudentServer.java

Open http://localhost:8080
