package com.freelancecommandcenter.proposal.application;

import java.util.UUID;

/** A revision of a draft is to be written; handled after the request's transaction commits. */
record ProposalDraftRequested(UUID draftId, int revision) {}
