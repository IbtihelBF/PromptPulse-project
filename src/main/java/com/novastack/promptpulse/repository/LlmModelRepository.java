package com.novastack.promptpulse.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import com.novastack.promptpulse.model.LlmModel;
import java.util.List;
public interface LlmModelRepository extends JpaRepository<LlmModel, Long> {
	List<LlmModel> findAll();
}
