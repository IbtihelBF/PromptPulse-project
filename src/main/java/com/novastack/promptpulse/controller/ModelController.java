package com.novastack.promptpulse.controller;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.novastack.promptpulse.dto.ModelResponse;
import com.novastack.promptpulse.service.ModelService;

@RestController
@RequestMapping("/api/models")
public class ModelController {
    private final ModelService modelService;
    public ModelController(ModelService modelService) {
        this.modelService = modelService;
    }

    @GetMapping
    public List<ModelResponse> getAllModels() {
        return modelService.getAllModels();
    }
}