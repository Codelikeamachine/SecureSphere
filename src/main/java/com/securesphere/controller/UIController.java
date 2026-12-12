package com.securesphere.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller to serve the React frontend (SPA - Single Page Application)
 * Routes all non-API requests to the main index.html file
 */
@Controller
public class UIController {

    /**
     * Serve the main index.html for all non-API routes
     * This enables React Router to handle client-side routing
     */
    @GetMapping(value = {"/", "/{x:[\\w\\-]+}", "/{x:^(?!api|actuator|swagger|v3).*$}/**"})
    public String index() {
        return "forward:/index.html";
    }
}

