package com.codenotfound.batch;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CapitalizeNamesJobScheduler {

  private static final Logger LOGGER = LoggerFactory.getLogger(CapitalizeNamesJobScheduler.class);

  private final JobOperator jobOperator;
  private final Job capitalizeNamesJob;
  private final AtomicBoolean enabled;

  public CapitalizeNamesJobScheduler(JobOperator jobOperator, Job capitalizeNamesJob,
      @Value("${app.schedule.enabled}") boolean enabled) {
    this.jobOperator = jobOperator;
    this.capitalizeNamesJob = capitalizeNamesJob;
    this.enabled = new AtomicBoolean(enabled);
  }

  @Scheduled(cron = "${app.schedule.cron}")
  public void runJob() throws JobInstanceAlreadyCompleteException,
      JobExecutionAlreadyRunningException, InvalidJobParametersException, JobRestartException {
    if (!enabled.get()) {
      return;
    }

    // a new parameter value for every run, so that every run is a new job instance
    JobParameters jobParameters = new JobParametersBuilder()
        .addLocalDateTime("time", LocalDateTime.now())
        .toJobParameters();
    LOGGER.info("starting the job");
    jobOperator.start(capitalizeNamesJob, jobParameters);
  }

  public boolean isEnabled() {
    return enabled.get();
  }

  public void setEnabled(boolean enabled) {
    if (this.enabled.getAndSet(enabled) != enabled) {
      LOGGER.info("schedule {}", enabled ? "enabled" : "disabled");
    }
  }
}
