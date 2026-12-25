# Spring Boot — Day 2: IoC, Dependency Injection and First Functional API

**Project:** Banking Platform | **Date:** 25 December 2026  
**Stack:** Java 21, Spring Boot 3.5.8, Maven  
**Branch:** `spring-boot-migration`

## 1. Objectives

- Understand IoC, DI, Spring beans and ApplicationContext.
- Register existing Bank and BankService classes as Spring beans.
- Connect the controller to business logic using constructor injection.
- Implement and manually test an account-count REST API.
- Run regression tests and prepare a Git checkpoint.

## 2. Inversion of Control (IoC)

IoC is a design principle in which responsibility for object creation, dependency resolution and lifecycle management is delegated to a container rather than handled directly by application code.

Manual creation:

```java
Bank bank = new Bank();
BankService service = new BankService(bank);
```

The application creates and connects both objects. With Spring, the container performs this wiring. DI is a technique used to implement IoC; the two terms are related but not identical.

## 3. Dependency Injection (DI)

DI supplies an object's dependencies from outside rather than requiring the object to construct them itself. Our original BankService already used manual constructor injection. Today we moved responsibility for wiring it to Spring.

Benefits include separation of construction from business logic, easier unit testing, explicit dependencies and easier replacement of implementations. DI does not eliminate all coupling or automatically guarantee shared instances.

Spring supports constructor, setter and field injection. Constructor injection is preferred for required dependencies because they are explicit and can be held in final fields.

## 4. Spring beans and ApplicationContext

A Spring bean is an object managed by the Spring IoC container. ApplicationContext is a Spring container interface that provides bean lookup, dependency resolution and lifecycle management, among other services.

`@SpringBootApplication` combines `@SpringBootConfiguration`, `@EnableAutoConfiguration` and `@ComponentScan`. In our project, the main class in `com.banking` establishes the default component-scanning base package.

Startup flow (simplified):

1. `SpringApplication.run()` bootstraps the application context.
2. Component scanning discovers eligible classes and registers bean definitions.
3. The container resolves dependencies and creates the required singleton beans by default.
4. Spring MVC registers controller request mappings.

| Annotation | Purpose |
|---|---|
| `@Component` | Generic component |
| `@Service` | Business/service layer component |
| `@Repository` | Persistence component; supports exception translation when configured |
| `@Controller` | MVC controller |
| `@RestController` | Controller with response-body semantics (`@Controller` + `@ResponseBody`) |

Stereotype annotations enable component discovery; the container, not the annotation itself, creates the instance.

## 5. Register Bank as a bean

Add `import org.springframework.stereotype.Component;` and `@Component` above the existing Bank class. Keep its account validation, add, retrieve and remove methods unchanged.

Relevant excerpt (not the complete class):

```java
@Component
public class Bank {
    private Map<String, Account> accounts;

    public Bank() {
        accounts = new HashMap<>();
    }

    public Collection<Account> getAccounts() {
        return accounts.values();
    }
    // Existing methods retained
}
```

By default, Spring creates one singleton instance per bean definition per container. Multiple consumers of the same singleton bean share its state. An explicit `new Bank()` creates a separate object and separate map; it is not automatically managed by Spring.

## 6. Register BankService and inject Bank

```java
package com.banking;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;

@Service
public class BankService implements BankingService {
    private Bank bank;

    public BankService(Bank bank) {
        this.bank = bank;
    }

    @Override
    public void transfer(String sourceActNum, String destActNum,
                         BigDecimal amount) {
        Account source = bank.getAccount(sourceActNum);
        Account destination = bank.getAccount(destActNum);
        source.withdraw(amount);
        destination.deposit(amount);
    }

    public int getAccountCount() {
        return bank.getAccounts().size();
    }
}
```

Since Spring Framework 4.3, a single constructor on a Spring bean does not require `@Autowired`. With multiple constructors, `@Autowired` can explicitly select the injection constructor. If no Bank bean is registered, the required dependency cannot be resolved and application startup fails (typically `UnsatisfiedDependencyException` with a missing-bean cause).

Optional improvement: declare the BankService dependency `private final Bank bank;` if it is never reassigned. This was not confirmed as a change today.

### Practical verification

Temporary print statements were added to both constructors. Confirmed console order:

```text
Bank object created
BankService object created
```

Spring must resolve Bank before invoking the BankService constructor. Remove the temporary print statements before committing (cleanup not yet confirmed).

## 7. Connect controller to service

```java
package com.banking.controller;

import com.banking.BankService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/banking")
public class BankingController {
    private final BankService bankService;

    public BankingController(BankService bankService) {
        this.bankService = bankService;
    }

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

    @GetMapping("/accounts/count")
    public int getAccountCount() {
        return bankService.getAccountCount();
    }
}
```

`final` prevents reassignment of the service reference; it does not make the service object immutable. The controller handles HTTP requests, the service coordinates business operations, and Bank currently handles in-memory storage. This separation makes it easier to replace storage later without putting persistence logic in the controller.

## 8. First functional REST API

| Property | Value |
|---|---|
| Method | GET |
| URL | `http://localhost:8080/api/banking/accounts/count` |
| Expected status | 200 OK |
| Confirmed response body | `0` |

Request flow:

```text
Browser → Spring MVC → BankingController
                         ↓
                     BankService
                         ↓
                     Bank.getAccounts()
                         ↓
                     HashMap.values().size()
                         ↓
                     int → HTTP response
```

`Map.values()` returns a Collection view. `Collection.size()` returns the number of elements. Unlike a hardcoded response, the count reflects the current contents of the injected Bank instance.

## 9. Mistakes encountered and resolved

| Mistake | Cause | Resolution |
|---|---|---|
| 404 before endpoint implementation | No handler mapped to the requested path | Implement the controller mapping |
| `return getAccountCount();` inside controller method | Unbounded self-recursion, which can cause StackOverflowError | `return bankService.getAccountCount();` |
| `/account/count` instead of `/accounts/count` | URL mismatch; planned URL would return 404 | Use plural `accounts` consistently |
| Assuming @Autowired is mandatory | Single-constructor injection rule misunderstood | Omit redundant annotation |
| Assuming account count stays zero without database | Confused in-memory storage with persistent storage | HashMap can store accounts during application lifetime |

## 10. In-memory storage and bean identity

| Scenario | API count |
|---|---:|
| Fresh application with empty map | 0 |
| Five valid accounts added to the same managed Bank | 5 |
| Application restarts without data initialization | 0 |
| Account added to a separate manually constructed Bank while managed Bank is empty | 0 |

MySQL will allow persistent storage across application restarts. It is not necessary for storing data temporarily in memory.

## 11. Interview questions and answers

**Q1. Why is it called Inversion of Control?**  
Control of object construction and wiring shifts from application code to the container.

**Q2. What is the difference between IoC and DI?**  
IoC is the broader principle; DI is a technique for supplying dependencies externally.

**Q3. Who creates a class annotated with @RestController?**  
Component scanning discovers its bean definition and the Spring container creates and manages its instance.

**Q4. Does @Component make every instance a Spring bean?**  
No. An object constructed manually using `new` is not automatically container-managed.

**Q5. Why use @Service instead of @Component for BankService?**  
Both support component scanning, but @Service expresses the business-layer role.

**Q6. Is @Autowired required for constructor injection?**  
No, if the bean class has a single constructor. Multiple constructors may require explicit selection.

**Q7. What happens when a required dependency is not registered?**  
Spring cannot resolve it; initialization of the dependent bean fails, normally causing startup failure for an eagerly initialized singleton.

**Q8. Which constructor runs first: Bank or BankService?**  
Bank, because it is a required constructor dependency of BankService.

**Q9. What is the default Spring bean scope?**  
Singleton: one instance per bean definition per container, not one instance globally across every JVM or application.

**Q10. Does singleton scope make a bean thread-safe?**  
No. Concurrent requests can access shared mutable state. Thread safety requires appropriate design and synchronization or transactional storage.

**Q11. Why use a final dependency field?**  
It prevents reference reassignment after initialization and makes the required dependency explicit.

**Q12. Why should the controller call a service rather than access storage directly?**  
To separate HTTP concerns from business logic and storage details, improving maintainability and testability.

**Q13. Can two classes have methods with the same name?**  
Yes. The receiver determines which instance method is called. An unqualified self-call in our controller caused recursion.

**Q14. What is the difference between in-memory and persistent storage?**  
In-memory state normally disappears on restart. Persistent storage retains committed data across application restarts.

**Q15. If a manually created Bank receives an account, will the managed Bank see it?**  
No, not in our implementation. Each Bank constructor creates its own HashMap.

## 12. Testing and current limitations

- Application startup: confirmed successful.
- Constructor creation order: confirmed by console output.
- Account-count endpoint: manually verified; response `0`.
- Existing regression tests: user confirmed all passed. Exact Day 2 test count was not reported; previous baseline was 17.
- Automated controller tests and nonzero account-count API verification are still pending.
- HashMap is not thread-safe; check-then-put is not atomic; `values()` exposes a live collection.
- Transfer currently performs withdrawal and deposit separately without transactional rollback guarantees.
- No database persistence or authentication yet. This is a learning implementation, not production-ready banking software.

## 13. Git checkpoint

Before committing, remove temporary print statements, format modified classes and rerun `mvn test` if code changed. Save this file as `Notes/SpringBoot-Day2.md`.

```bash
git status
git add .
git commit -m "Spring Boot Day 2: configure dependency injection and account count API"
git push
```

Review staged changes before committing. Cleanup, notes placement, commit and push are not yet confirmed.

## 14. Next session — Day 3

Implement account creation and retrieval APIs incrementally. Learn POST, GET, `@RequestBody`, `@PathVariable`, JSON serialization/deserialization and appropriate HTTP responses. Use sample data only. Continue with persistence, validation and automated API testing in subsequent sessions.
