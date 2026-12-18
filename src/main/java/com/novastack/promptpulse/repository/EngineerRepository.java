package com.novastack.promptpulse.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import com.novastack.promptpulse.model.Engineer;
import java.util.List;
public interface EngineerRepository  extends JpaRepository<Engineer, Long> {
	List<Engineer> findAll();
}
