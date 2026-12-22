package com.example.voie.repository;

import com.example.voie.entity.ConversationMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConversationMessageRepository extends JpaRepository<ConversationMessage, String> {
    List<ConversationMessage> findByConversation_IdOrderBySentAtAsc(String conversationId);

    List<ConversationMessage> findByConversation_IdOrderByOrderRoundAscSentAtAsc(String conversationId);
}
