package com.booktalk.domain.feedback;

import com.booktalk.domain.admin.dto.AdminPage;
import com.booktalk.domain.feedback.dto.AdminFeedbackItem;
import com.booktalk.domain.feedback.dto.FeedbackCreateRequest;
import com.booktalk.global.security.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final CurrentUserResolver currentUserResolver;

    @Transactional
    public void create(FeedbackCreateRequest request) {
        feedbackRepository.save(new Feedback(currentUserResolver.getCurrentUser(), request.content().strip()));
    }

    public AdminPage<AdminFeedbackItem> list(Pageable pageable) {
        return AdminPage.of(feedbackRepository.findAllBy(pageable).map(AdminFeedbackItem::from));
    }
}
