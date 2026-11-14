package com.office.supplies.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RequestStatusTest {

    @Test
    void newRequestCanBeApprovedRejectedOrCancelled() {
        assertThat(RequestStatus.NEW.allowedTransitions())
                .containsExactlyInAnyOrder(RequestStatus.APPROVED, RequestStatus.REJECTED,
                        RequestStatus.CANCELLED);
        assertThat(RequestStatus.NEW.isEditable()).isTrue();
        assertThat(RequestStatus.NEW.isTerminal()).isFalse();
    }

    @Test
    void approvedRequestCanOnlyBeCompletedOrCancelled() {
        assertThat(RequestStatus.APPROVED.allowedTransitions())
                .containsExactlyInAnyOrder(RequestStatus.COMPLETED, RequestStatus.CANCELLED);
        assertThat(RequestStatus.APPROVED.isEditable()).isFalse();
    }

    @Test
    void terminalStatusesHaveNoTransitions() {
        assertThat(RequestStatus.REJECTED.isTerminal()).isTrue();
        assertThat(RequestStatus.COMPLETED.isTerminal()).isTrue();
        assertThat(RequestStatus.CANCELLED.isTerminal()).isTrue();
    }

    @Test
    void transitionCheckRejectsInvalidTargets() {
        assertThat(RequestStatus.NEW.canTransitionTo(RequestStatus.APPROVED)).isTrue();
        assertThat(RequestStatus.NEW.canTransitionTo(RequestStatus.COMPLETED)).isFalse();
        assertThat(RequestStatus.COMPLETED.canTransitionTo(RequestStatus.NEW)).isFalse();
        assertThat(RequestStatus.NEW.canTransitionTo(null)).isFalse();
    }
}
