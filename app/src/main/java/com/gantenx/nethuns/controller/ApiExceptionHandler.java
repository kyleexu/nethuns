package com.gantenx.nethuns.controller;

import com.gantenx.nethuns.controller.model.ErrorBody;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.gantenx.nethuns.commons.AuthNotConfiguredException;
import com.gantenx.nethuns.commons.UnauthorizedException;
import com.gantenx.nethuns.commons.FeeTemplateNotFoundException;
import com.gantenx.nethuns.commons.IndicatorNotFoundException;
import com.gantenx.nethuns.commons.JobNotFoundException;
import com.gantenx.nethuns.commons.ReportNotFoundException;
import com.gantenx.nethuns.commons.StrategyNotFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ReportNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody notFound(ReportNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(StrategyNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody strategyNotFound(StrategyNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(JobNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody jobNotFound(JobNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(IndicatorNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody indicatorNotFound(IndicatorNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(FeeTemplateNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorBody feeTemplateNotFound(FeeTemplateNotFoundException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorBody unauthorized(UnauthorizedException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(AuthNotConfiguredException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public ErrorBody authNotConfigured(AuthNotConfiguredException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorBody badRequest(IllegalArgumentException exception) {
        return ErrorBody.of(exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorBody conflict(IllegalStateException exception) {
        return ErrorBody.of(exception.getMessage());
    }
}
