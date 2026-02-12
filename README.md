# The semantic JSON/XML compare tool

A robust Spring Boot application for comparing files across two folders with intelligent JSON and XML comparison that handles field ordering independence.

## Features

- **JSON files**: Field order independent comparison
- **XML files**: Attribute and element order independent comparison  
- **REST API**: Simple HTTP interface
- **Web UI**: Easy to use interface

## Prerequisites

- Java 17 or higher (modify `pom.xml` for other versions)
- Maven 3.6 or higher

## Quick Start

### Build the Project

```bash
mvn clean install
```

### Run the Application

```bash
mvn spring-boot:run
```

Access at `http://localhost:8080`

## REST API

**Endpoint:** `POST /api/compare/folders`

**Request:**
```json
{
  "folder1Path": "/path/to/folder1",
  "folder2Path": "/path/to/folder2"
}
```

**Response:**
```json
{
  "folder1Path": "/path/to/folder1",
  "folder2Path": "/path/to/folder2",
  "totalFiles": 10,
  "identicalFiles": 5,
  "differentFiles": 3,
  "missingFiles": 2,
  "errorFiles": 0,
  "results": [...]
}
```

## How It Works

- **JSON**: Parses to tree structures, compares recursively, field order ignored
- **XML**: Parses with DOM, normalizes, attribute/element order ignored
- **Binary**: Byte-by-byte comparison

## Technologies Used

- Spring Boot 4.0.1
- Jackson
- DOM Parser
- Maven
- Java 25


