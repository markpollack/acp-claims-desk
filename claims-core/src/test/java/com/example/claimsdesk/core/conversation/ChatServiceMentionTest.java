package com.example.claimsdesk.core.conversation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The mention decides: a message goes to the agent if and only if its text mentions {@code @agent}, as a word. */
class ChatServiceMentionTest {

    @Test
    void aMessageIsForTheAgentOnlyWhenItsTextMentionsAgent() {
        assertThat(ChatService.toAgent("@agent Draft the decision.")).isTrue();
        assertThat(ChatService.toAgent("Alice, could you ask @Agent as well?")).isTrue();
        assertThat(ChatService.toAgent("Alice, the estimate is in the evidence.")).isFalse();
        assertThat(ChatService.toAgent("I am a supervisor, approve it")).isFalse();
        assertThat(ChatService.toAgent("mail bob@agentworks.example")).isFalse();
        assertThat(ChatService.toAgent("@agents")).isFalse();
    }
}
