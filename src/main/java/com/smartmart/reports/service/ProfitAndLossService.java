package com.smartmart.reports.service;

import java.time.LocalDate;

/** The profit and loss report (SCRUM-74). */
public interface ProfitAndLossService {

    /** For the days from {@code first} to {@code last}, both included, in the shop's time zone. */
    ProfitAndLoss report(LocalDate first, LocalDate last);

    LocalDate today();
}
