package tn.esprit.studentmanagement.monitoring;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StudentMetricsTest {

    private SimpleMeterRegistry registry;
    private StudentMetrics studentMetrics;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        studentMetrics = new StudentMetrics(registry);
    }

    @AfterEach
    void tearDown() {
        registry.close();
    }

    @Test
    void incrementCreated_incrementsCounter() {
        studentMetrics.incrementCreated();

        assertEquals(1.0, registry.counter("students.created").count());
    }

    @Test
    void incrementDeleted_incrementsCounter() {
        studentMetrics.incrementDeleted();

        assertEquals(1.0, registry.counter("students.deleted").count());
    }

    @Test
    void incrementRetrieved_incrementsCounter() {
        studentMetrics.incrementRetrieved();

        assertEquals(1.0, registry.counter("students.retrieved").count());
    }

    @Test
    void incrementListed_incrementsCounter() {
        studentMetrics.incrementListed();

        assertEquals(1.0, registry.counter("students.listed").count());
    }
}
