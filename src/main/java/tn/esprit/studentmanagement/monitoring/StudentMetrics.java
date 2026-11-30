package tn.esprit.studentmanagement.monitoring;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class StudentMetrics {

    private final Counter studentsCreated;
    private final Counter studentsDeleted;
    private final Counter studentsRetrieved;
    private final Counter studentsListed;

    public StudentMetrics(MeterRegistry registry) {
        this.studentsCreated = Counter.builder("students.created")
                .description("Number of students created")
                .register(registry);

        this.studentsDeleted = Counter.builder("students.deleted")
                .description("Number of students deleted")
                .register(registry);

        this.studentsRetrieved = Counter.builder("students.retrieved")
                .description("Number of student retrievals by ID")
                .register(registry);

        this.studentsListed = Counter.builder("students.listed")
                .description("Number of student list retrievals")
                .register(registry);
    }

    public void incrementCreated() {
        studentsCreated.increment();
    }

    public void incrementDeleted() {
        studentsDeleted.increment();
    }

    public void incrementRetrieved() {
        studentsRetrieved.increment();
    }

    public void incrementListed() {
        studentsListed.increment();
    }
}
