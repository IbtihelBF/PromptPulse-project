package com.novastack.promptpulse.service;

import java.util.List;
import org.springframework.stereotype.Service;
import com.novastack.promptpulse.dto.EngineerResponse;
import com.novastack.promptpulse.dto.QuotaResponse;
import com.novastack.promptpulse.exception.ResourceNotFoundException;
import com.novastack.promptpulse.model.Engineer;
import com.novastack.promptpulse.repository.EngineerRepository;

@Service
public class EngineerService {

    private final EngineerRepository engineerRepository;
    private final UsageService usageService;
    public EngineerService(EngineerRepository engineerRepository, UsageService usageService) {
        this.engineerRepository = engineerRepository;
        this.usageService = usageService;
    }

    public List<EngineerResponse> getAllEngineers() {
        return engineerRepository.findAll()
                .stream()
                .map(e -> new EngineerResponse(
                        e.getId(),
                        e.getFullName(),
                        e.getTeam(),
                        e.getMonthlyTokenLimit(),
                        e.isActive()
                ))
                .toList();
    }

    public QuotaResponse getQuota(Long id) {

        Engineer engineer = engineerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException( "Engineer not found: " + id ));

        Long limit = engineer.getMonthlyTokenLimit();

        if (limit == null || limit <= 0) {
            throw new IllegalArgumentException( "Engineer has no valid monthly token limit.");
        }

        Long consumed = usageService.getMonthlyConsumedTokens(id);
        Long remaining = Math.max(0L, limit - consumed);

        double percentage = consumed * 100.0 / limit;
        String status;
        if (percentage >= 100) {
            status = "Quota reached";
        } else if (percentage >= 80) {
            status = "Near limit";
        } else {
            status = "Normal";
        }

        return new QuotaResponse(
                engineer.getId(),
                engineer.getFullName(),
                limit,
                consumed,
                remaining,
                Math.round(percentage * 100.0) / 100.0,
                status
        );
    }
}