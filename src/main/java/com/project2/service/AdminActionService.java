package com.project2.service;

import com.project2.model.AdminAction;
import com.project2.model.Report;
import com.project2.model.User;
import com.project2.repository.AdminActionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class AdminActionService {

    private final AdminActionRepository adminActionRepository;

    public AdminActionService(AdminActionRepository adminActionRepository) {
        this.adminActionRepository = adminActionRepository;
    }

    @Transactional
    public AdminAction logAction(User admin, Report report, String actionTaken, String notes) {
        AdminAction action = new AdminAction();
        action.setAdmin(admin);
        action.setReport(report);
        action.setActionTaken(actionTaken);
        action.setNotes(notes);
        return adminActionRepository.save(action);
    }

    public List<AdminAction> getActionsForReport(Report report) {
        return adminActionRepository.findByReport(report);
    }
}
