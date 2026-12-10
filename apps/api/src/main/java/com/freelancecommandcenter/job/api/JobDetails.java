package com.freelancecommandcenter.job.api;

import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.util.List;
import java.util.Optional;

/**
 * What another module may read about one job.
 *
 * @param description plain text, often cut short by the platform's e-mail
 * @param budget the budget in words, such as "Fixed price: 250–750 USD"
 */
public record JobDetails(
        JobId id,
        PlatformCode platform,
        String title,
        String description,
        Optional<String> budget,
        List<String> skills,
        URI url) {}
