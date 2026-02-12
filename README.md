# The semantic JSON/XML compare tool

A modern Spring Boot 4.x application built with Java 25 features for comparing files across two folders with intelligent JSON and XML comparison that handles field ordering independence.

## Features

- **JSON files**: Field order independent comparison
- **XML files**: Attribute and element order independent comparison  
- **Binary files**: Byte-by-byte comparison
- **REST API**: Simple HTTP interface
- **Web UI**: Easy to use interface

## Java 25 & Spring Boot 4.x Features

This project leverages cutting-edge Java and Spring technologies:

- **Java Records**: Modern immutable data carriers for request/response objects
- **Pattern Matching**: Switch expressions with type patterns and guards in file type detection
- **Sealed Classes**: Type-safe exception hierarchy using sealed exceptions
- **Text Blocks**: Multi-line string literals for error reporting
- **Virtual Threads**: Spring Boot 4.x thread pool optimization (spring.threads.virtual.enabled)
- **Modern Annotations**: @Validated, @RequiredArgsConstructor from Lombok

## Prerequisites

- Java 25 or higher
- Maven 3.6 or higher
- Spring Boot 4.x (configured in pom.xml)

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

## Technologies

- **Java 25** - Pattern matching, sealed classes, records, text blocks
- **Spring Boot 4.0.1** - Virtual threads support, enhanced validation
- **Jackson** - JSON processing with object mapping
- **DOM Parser** - XML processing with normalization
- **Lombok** - Boilerplate code reduction with annotations
- **Maven 3.13** - Build automation and dependency management
- **SLF4J** - Logging with performance optimization
- **Tomcat Servlet** - Embedded web server with thread pool optimization


