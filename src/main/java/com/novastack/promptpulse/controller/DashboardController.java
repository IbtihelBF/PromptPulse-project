package com.novastack.promptpulse.controller;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.novastack.promptpulse.model.Engineer;
import com.novastack.promptpulse.model.LlmModel;
import com.novastack.promptpulse.model.UsageLog;
import com.novastack.promptpulse.repository.EngineerRepository;
import com.novastack.promptpulse.repository.LlmModelRepository;
import com.novastack.promptpulse.repository.UsageLogRepository;
import com.novastack.promptpulse.service.AiAssistantService;

@Controller
@RequestMapping("/web")
public class DashboardController {
    private final EngineerRepository engineerRepository;
    private final LlmModelRepository modelRepository;
    private final UsageLogRepository usageRepository;
    private final AiAssistantService aiAssistantService;

    public DashboardController(EngineerRepository engineerRepository, LlmModelRepository modelRepository, UsageLogRepository usageRepository, AiAssistantService aiAssistantService) {
        this.engineerRepository = engineerRepository;
        this.modelRepository = modelRepository;
        this.usageRepository = usageRepository;
        this.aiAssistantService = aiAssistantService;
    }

    @GetMapping({"", "/"})
    public String dashboard(Model model) {
        prepareDashboard(model);
        model.addAttribute("chatOpen", false);
        return "dashboard";
    }

    private void prepareDashboard(Model model) {
        List<Engineer> engineers = engineerRepository.findAll();
        List<LlmModel> models = modelRepository.findAll();
        List<UsageLog> usages = usageRepository.findAllByOrderByUsedAtDesc();

        LocalDateTime start = YearMonth.now().atDay(1).atStartOfDay();

        LocalDateTime end = YearMonth.now().plusMonths(1)
                        .atDay(1).atStartOfDay();

        long totalTokens = 0;
        for (Engineer engineer : engineers) {
            Long consumed = usageRepository.calculateMonthlyConsumedTokens( engineer.getId(), start, end);
            totalTokens += consumed == null ? 0 : consumed;
        }
        
        model.addAttribute("engineers", engineers);
        model.addAttribute("models", models);
        model.addAttribute("usages", usages);
        model.addAttribute("totalTokens", totalTokens);
        model.addAttribute("engineerCount", engineers.size());
        model.addAttribute("modelCount", models.size());
        model.addAttribute("usageCount", usages.size());
        if (!model.containsAttribute("conversationId")) {
            model.addAttribute(
                    "conversationId",
                    UUID.randomUUID().toString()
            );
        }
    }

    @GetMapping("/engineers")
    public String engineers(Model model) {
        List<Engineer> engineers = engineerRepository.findAll();

        LocalDateTime start = YearMonth.now().atDay(1).atStartOfDay();

        LocalDateTime end = YearMonth.now().plusMonths(1)
                        .atDay(1).atStartOfDay();

        List<EngineerQuota> quotas = engineers.stream()
                .map(engineer -> {
                    Long result =usageRepository.calculateMonthlyConsumedTokens(
                                    engineer.getId(), start, end);

                    long consumed = result == null ? 0 : result;

                    long limit = engineer.getMonthlyTokenLimit() == null
                                    ? 0
                                    : engineer.getMonthlyTokenLimit();

                    long remaining = Math.max(0, limit - consumed);

                    double percentage =
                            limit > 0
                                    ? Math.min(100.0,
                                            consumed * 100.0 / limit)
                                    : 0;

                    String status =
                            limit == 0 ? "No quota"
                            : consumed >= limit ? "Limit reached"
                            : percentage >= 80 ? "Near limit"
                            : "Normal";

                    return new EngineerQuota( engineer,consumed,remaining,percentage,status );
                })
                .toList();

        model.addAttribute("quotas", quotas);
        return "engineers";
    }

    @GetMapping("/models")
    public String models(Model model) {
        model.addAttribute( "models", modelRepository.findAll());
        return "models";
    }

    @GetMapping("/usages")
    public String usages(Model model) {
        model.addAttribute( "usages", usageRepository.findAllByOrderByUsedAtDesc() );
        return "usages";
    }

    @GetMapping("/usages/new")
    public String newUsage(Model model) {
        model.addAttribute(
                "engineers",
                engineerRepository.findAll()
        );

        model.addAttribute(
                "models",
                modelRepository.findAll()
        );
        return "add-usage";
    }

    @PostMapping("/usages")
    public String saveUsage(
            @RequestParam Long engineerId,
            @RequestParam Long modelId,
            @RequestParam Long inputTokens,
            @RequestParam Long outputTokens,
            @RequestParam String purpose,
            RedirectAttributes redirectAttributes) {
        if (inputTokens < 0 || outputTokens < 0) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Token values cannot be negative."
            );
            return "redirect:/web/usages/new";
        }

        Engineer engineer =engineerRepository.findById(engineerId).orElse(null);

        LlmModel llmModel = modelRepository.findById(modelId).orElse(null);

        if (engineer == null || llmModel == null) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Please select a valid engineer and model."
            );

            return "redirect:/web/usages/new";
        }

        if (purpose == null || purpose.isBlank() || purpose.trim().length() > 255) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Purpose is required and must not exceed 255 characters."
            );

            return "redirect:/web/usages/new";
        }

        UsageLog usage = new UsageLog(
                engineer,
                llmModel,
                inputTokens,
                outputTokens,
                purpose.trim(),
                LocalDateTime.now()
        );

        usageRepository.save(usage);
        redirectAttributes.addFlashAttribute(
                "success",
                "Usage event recorded successfully."
        );

        return "redirect:/web/usages";
    }
    @GetMapping("/assistant")
    public String openAssistant( @RequestParam(required = false) String question, Model model) {

        model.addAttribute("conversationId", UUID.randomUUID().toString());
        prepareDashboard(model);

        model.addAttribute("chatOpen", true);
        if (question != null && !question.isBlank()) {
            String conversationId = (String) model.getAttribute("conversationId");
            model.addAttribute("question", question);
            model.addAttribute("draftQuestion", "");

            try {
                String answer = aiAssistantService.ask(
                        question.trim(),
                        conversationId
                );
                model.addAttribute("answer", answer);

            } catch (Exception e) {
                e.printStackTrace();

                model.addAttribute(
                        "error",
                        "Unable to retrieve the information. Check the AI and MCP servers."
                );
            }
        }

        return "dashboard";
    }
    @PostMapping("/assistant")
    public String askAssistant( @RequestParam String question, @RequestParam String conversationId, Model model) {
        model.addAttribute("question", question);
        model.addAttribute("conversationId", conversationId);
        model.addAttribute("chatOpen", true);
        try {
            String answer = aiAssistantService.ask(
                question,
                conversationId
            );
            model.addAttribute("answer", answer);

        } catch (Exception e) {
            e.printStackTrace();
            model.addAttribute(
                "error",
                "Unable to retrieve database information. Check the MCP server."
            );
        }

        prepareDashboard(model);
        model.addAttribute("chatOpen", true);

        return "dashboard";
    }

    public record EngineerQuota(
            Engineer engineer,
            long consumed,
            long remaining,
            double percentage,
            String status
    ) {}
}
