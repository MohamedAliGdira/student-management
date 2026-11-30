package tn.esprit.studentmanagement.services;

import lombok.AllArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tn.esprit.studentmanagement.entities.Student;
import tn.esprit.studentmanagement.monitoring.StudentMetrics;
import tn.esprit.studentmanagement.repositories.StudentRepository;

import java.util.List;

@Service
public class StudentService implements IStudentService {

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private StudentMetrics studentMetrics;

    public List<Student> getAllStudents() {
        studentMetrics.incrementListed();
        return studentRepository.findAll();
    }

    public Student getStudentById(Long id) {
        studentMetrics.incrementRetrieved();
        return studentRepository.findById(id).orElse(null);
    }

    public Student saveStudent(Student student) {
        Student savedStudent = studentRepository.save(student);
        studentMetrics.incrementCreated();
        return savedStudent;
    }

    public void deleteStudent(Long id) {
        studentRepository.deleteById(id);
        studentMetrics.incrementDeleted();
    }
}
