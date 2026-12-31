
package com.lac.chatbot.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class FrontendController {

    @GetMapping({
        "/",
        "/login",
        "/register",
        "/chat",
        "/chat/{conversationId}",
        "/support",
        "/profile",
        "/admin",
        "/admin/documents",
        "/admin/users",
        "/admin/feedback",
        "/admin/languages",
        "/admin/faqs",
        "/admin/support",
        "/admin/logs",
        "/admin/settings"
    })
    public String forwardToFrontend() {
        return "forward:/index.html";
    }
}
