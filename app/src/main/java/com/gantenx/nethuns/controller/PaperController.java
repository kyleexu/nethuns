package com.gantenx.nethuns.controller;

import java.util.List;

import com.gantenx.nethuns.controller.model.IdResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.model.job.Job;
import com.gantenx.nethuns.model.job.JobChart;
import com.gantenx.nethuns.job.JobService;
import com.gantenx.nethuns.model.job.JobStart;

@RestController
@RequestMapping("/api/papers")
public class PaperController {

    private final JobService jobs;

    public PaperController(JobService jobs) {
        this.jobs = jobs;
    }

    @GetMapping
    public List<Job> list() {
        return jobs.listPaper();
    }

    @PostMapping
    public Job start(@RequestBody(required = false) JobStart start) {
        return jobs.start(JobStart.paper(start));
    }

    @GetMapping("/{id}")
    public Job detail(@PathVariable("id") String id) {
        return jobs.getPaper(id);
    }

    @GetMapping("/{id}/chart")
    public JobChart chart(@PathVariable("id") String id) {
        return jobs.paperChart(id);
    }

    @PostMapping("/{id}/stop")
    public Job stop(@PathVariable("id") String id) {
        return jobs.stopPaper(id);
    }

    @DeleteMapping("/{id}")
    public IdResponse delete(@PathVariable("id") String id) {
        return jobs.deletePaper(id);
    }
}
