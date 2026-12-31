package com.inmaytide.orbit.iam.controller;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
public class RootController {

    /**
     * Acknowledges the Knife4j connectivity probe with HTTP 204 and no response body.
     */
    @GetMapping("/")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void acknowledgeProbe() {
    }

}
