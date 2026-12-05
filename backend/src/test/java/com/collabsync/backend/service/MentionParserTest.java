package com.collabsync.backend.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MentionParserTest {

    @Test
    void extractsDistinctLowerCasedMentionsInOrder() {
        assertThat(MentionParser.usernames("@Bob can you review? cc @alice_k and @bob"))
                .containsExactly("bob", "alice_k");
    }

    @Test
    void ignoresEmailAddresses() {
        assertThat(MentionParser.usernames("mail me at someone@example.com")).isEmpty();
    }

    @Test
    void stripsTrailingPunctuation() {
        assertThat(MentionParser.usernames("thanks @carol.")).containsExactly("carol");
    }

    @Test
    void ignoresTooShortHandlesAndNullText() {
        assertThat(MentionParser.usernames("hi @ab")).isEmpty();
        assertThat(MentionParser.usernames(null)).isEmpty();
    }
}
