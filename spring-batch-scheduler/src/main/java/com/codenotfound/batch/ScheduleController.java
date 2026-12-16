package com.codenotfound.batch;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/schedule")
public class ScheduleController {

  private final CapitalizeNamesJobScheduler scheduler;

  public ScheduleController(CapitalizeNamesJobScheduler scheduler) {
    this.scheduler = scheduler;
  }

  @GetMapping
  public ScheduleStatus status() {
    return new ScheduleStatus(scheduler.isEnabled());
  }

  @PostMapping("/enable")
  public ScheduleStatus enable() {
    scheduler.setEnabled(true);
    return status();
  }

  @PostMapping("/disable")
  public ScheduleStatus disable() {
    scheduler.setEnabled(false);
    return status();
  }

  public record ScheduleStatus(boolean enabled) {
  }
}
