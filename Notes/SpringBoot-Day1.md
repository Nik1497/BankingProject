# Spring Boot — Day 1: Migration and First REST API

## 1. Objective and outcome
Migrate the existing Core Java Banking Platform to Spring Boot without rewriting the existing domain and service classes. Establish a running web application and implement the first REST endpoints.

- Java 21, Maven, Spring Boot 3.5.8 (selected learning version).
- Migration branch: `spring-boot-migration`.
- Baseline: 17 existing unit tests passed before migration.
- Existing tests passed after dependency changes and after controller implementation.
- Embedded Tomcat started successfully on port 8080.
- Three GET endpoints manually verified.
- Automated controller tests, database integration and security are not implemented in this session.

## 2. Maven configuration

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>3.5.8</version>
        <relativePath/>
    </parent>
    <groupId>com.banking</groupId>
    <artifactId>banking-platform</artifactId>
    <version>1.0-SNAPSHOT</version>
    <properties>
        <java.version>21</java.version>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    </properties>
    <dependencies>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-test</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>
    <build>
        <plugins>
            <plugin>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-maven-plugin</artifactId>
            </plugin>
        </plugins>
    </build>
</project>
```

This POM reconstructs the changes made during the session; compare it with the actual local POM before committing.

### Parent POM and BOM
The parent POM supplies inherited dependency management, plugin management and build defaults. It inherits Spring Boot's dependency management from `spring-boot-dependencies`, a BOM (Bill of Materials). Managed versions do not automatically add dependencies to the classpath. A starter adds a curated set of dependencies, including transitive dependencies.

The parent uses `java.version` to configure the compiler release. An empty `relativePath` prevents Maven from looking for a parent POM at its default relative filesystem location.

### Web starter
`spring-boot-starter-web` brings Spring MVC, embedded Tomcat by default, JSON support through Jackson, and the underlying Spring Boot infrastructure. Auto-configuration uses classpath contents, configuration properties and other conditions.

### Test starter
Replaces the explicitly versioned JUnit Jupiter dependency. Provides JUnit Jupiter, Mockito, AssertJ, Spring Test, MockMvc support and JSONassert. Test scope keeps these dependencies off the normal runtime classpath.

### Maven plugin
The Spring Boot Maven plugin supports running and repackaging the application into an executable JAR. Unlike a dependency, a plugin executes build tasks.

```bash
mvn clean test
mvn spring-boot:run
mvn clean package
java -jar target/banking-platform-1.0-SNAPSHOT.jar
```

The last two commands are reference commands, not confirmed execution results. If multiple main classes cause ambiguity, explicitly configure the Boot main class in the plugin.

## 3. Spring Boot entry point

```java
package com.banking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BankingPlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(BankingPlatformApplication.class, args);
    }
}
```

`@SpringBootApplication` combines:
- `@SpringBootConfiguration`: identifies the Boot configuration class; itself a specialization of `@Configuration`.
- `@EnableAutoConfiguration`: conditionally configures the application.
- `@ComponentScan`: discovers eligible Spring components in the annotated class's package and subpackages by default.

`SpringApplication.run()` creates and refreshes the application context, loads configuration, initializes beans and starts the embedded server for a servlet web application.

### Component scanning
Place the main class in the root package `com.banking` so that eligible components in `com.banking.controller`, `com.banking.service` and other subpackages can be discovered. Not every Java class becomes a bean automatically.

If the main class must reside in a narrower package, configure:

```java
@SpringBootApplication(scanBasePackages = "com.banking")
```

Multiple packages: `scanBasePackages = {"com.banking", "com.common"}`. This attribute controls component scanning, not JPA entity or repository scanning. Our root-package placement makes explicit configuration unnecessary.

## 4. First REST controller

```java
package com.banking.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/banking")
public class BankingController {
    @GetMapping
    public String welcome() {
        return "Welcome to home!";
    }

    @GetMapping("/abc")
    public String abcTest() {
        return "Working";
    }

    @GetMapping("/health")
    public String healthCheck() {
        return "Your health is good";
    }
}
```

The response strings are retained from the learner's implementation; indentation is normalized. The health endpoint is a learning example, not a production readiness check.

### Annotation meanings
- `@RestController` combines `@Controller` and `@ResponseBody`. It identifies a controller and applies response-body semantics to handler return values.
- `@Controller` alone normally uses view resolution for String return values unless response-body semantics are explicitly requested.
- `@RequestMapping` at class level supplies a common path and optionally other mapping conditions. It is not mandatory.
- `@GetMapping` maps GET requests; it is a composed annotation equivalent to `@RequestMapping(method = RequestMethod.GET)` with the specified path.
- `@ResponseBody` writes the return value through an appropriate HTTP message converter.

Memory aid: WHO = RestController; WHERE = class-level RequestMapping; WHICH GET HANDLER = GetMapping.

## 5. URL mapping: mistake and correction

Final endpoint path = class-level path + method-level path (for our simple literal mappings).

Incorrect:
```java
@RequestMapping("/api/banking") // class level
// Inside class:
@GetMapping("/api/banking/abc")
```
Actual path: `/api/banking/api/banking/abc`.

Correct: `@GetMapping("/abc")` inside the controller. Actual path: `/api/banking/abc`.

The same correction applies to `/health`. A class-level mapping alone does not create a callable endpoint. An empty `@GetMapping` on a method maps GET to the class-level path itself.

### Manual API verification
Base URL: `http://localhost:8080`

| HTTP method | Path | Response | Expected status |
|---|---|---|---|
| GET | /api/banking | Welcome to home! | 200 |
| GET | /api/banking/abc | Working | 200 |
| GET | /api/banking/health | Your health is good | 200 |
| GET | /api/banking/unknown | No matching endpoint | 404 |

The first three were marked verified in the session. The fourth is an expected negative case, not a confirmed manual test. A wrong HTTP method on an otherwise matching path can yield 405 Method Not Allowed.

## 6. Spring MVC request lifecycle

```text
Browser / Postman
  -> Embedded Tomcat
  -> DispatcherServlet
  -> HandlerMapping identifies matching handler
  -> HandlerAdapter invokes controller method
  -> Return value handler / HttpMessageConverter writes response
  -> HTTP response to client
```

DispatcherServlet is the front controller coordinating request processing. HandlerMapping selects a handler based on URL, HTTP method and other conditions. HandlerAdapter invokes the handler and supports argument resolution and return-value handling. For our String response, a suitable String message converter writes the response body. The flow is simplified; filters, interceptors and exception handling may also participate.

## 7. Interview questions and answers

**Q1. What is the difference between a parent POM and a dependency?**
A parent supplies inherited Maven configuration and dependency/plugin management. A dependency adds a library to the relevant classpath.

**Q2. Why is no version specified for the web starter?**
Spring Boot's inherited dependency management supplies the managed version through its BOM. The learner correctly identified that it depends on the Spring Boot version.

**Q3. What is the difference between a Maven dependency and plugin?**
A dependency provides application or test libraries; a plugin performs build tasks such as compilation, testing, running and packaging.

**Q4. What does @SpringBootApplication contain?**
`@SpringBootConfiguration`, `@EnableAutoConfiguration` and `@ComponentScan`.

**Q5. Why place the main class in the root package?**
Default component scanning starts from the annotated class's package and includes subpackages. Root placement covers eligible components throughout the application.

**Q6. How do you scan a different package?**
Use the `scanBasePackages` annotation attribute, for example `@SpringBootApplication(scanBasePackages = "com.banking")`. It is an attribute, not a method call.

**Q7. What is the difference between @Controller and @RestController?**
`@RestController` combines `@Controller` and `@ResponseBody`; handler return values are written to the response body rather than normally being interpreted as view names.

**Q8. Is class-level @RequestMapping mandatory?**
No. A method can declare its full path directly. A common class-level prefix reduces repetition.

**Q9. What happens if only the class-level path is requested?**
Without a matching handler method, the request normally returns 404. An empty `@GetMapping` on a handler allows GET requests to the base path.

**Q10. How does Spring select the method to execute?**
DispatcherServlet uses HandlerMapping to identify the handler based on HTTP method, path and other mapping conditions. HandlerAdapter invokes it.

**Q11. What happens if the class-level path is repeated at method level?**
For the literal paths in our controller, the two paths combine, creating a duplicated prefix. Avoid repeating the common path.

### Recall exercise completed
Given `@RequestMapping("/api/customer")`, an empty `@GetMapping` returning `Welcome Customer`, and `@GetMapping("/details")` returning `Customer details`:
- `/api/customer` -> Welcome Customer
- `/api/customer/details` -> Customer details
- `/api/customer/health` -> 404
All three answers were correct.

## 8. Regression testing and Git

```bash
mvn clean test
```
Existing tests passed according to the learner's final confirmation. The pre-migration baseline was 17 tests; the exact final count was not separately supplied. Passing existing tests does not establish automated coverage of the new REST controller.

Save this file as `Notes/SpringBoot-Day1.md` (adjust capitalization to match the existing repository).

```bash
git status
git diff
git add pom.xml src/main/java Notes/SpringBoot-Day1.md
git diff --cached
git commit -m "Migrate banking platform to Spring Boot and add first REST endpoints"
git push -u origin spring-boot-migration
```

Review staged changes before committing; do not include secrets or generated files. Git commit and push remain pending until confirmed.

## 9. Next session (proposed)
Introduce Spring-managed service beans and constructor dependency injection. Connect a REST controller to existing banking business logic, then progress to request/response models and database integration. Keep business rules out of controllers. Continue one practical step at a time.
