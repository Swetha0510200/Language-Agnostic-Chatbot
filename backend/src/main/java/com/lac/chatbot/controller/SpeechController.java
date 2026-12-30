package com.lac.chatbot.controller;

import com.lac.chatbot.dto.SpeechDtos.*;
import com.lac.chatbot.service.BhashiniService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/speech")
public class SpeechController {

    private final BhashiniService bhashiniService;

    public SpeechController(BhashiniService bhashiniService) {
        this.bhashiniService = bhashiniService;
    }

    @PostMapping("/transcribe")
    public ResponseEntity<TranscribeResponse> transcribe(@Valid @RequestBody TranscribeRequest request) {
        BhashiniService.BhashiniResult result = bhashiniService.transcribe(
                request.audioBase64(), request.languageCode(), request.audioFormat());

        if (result.success()) {
            return ResponseEntity.ok(new TranscribeResponse(
                    true, "BHASHINI_ASR", result.output(), request.languageCode(),
                    "Transcribed via BHASHINI ASR."
            ));
        }

        return ResponseEntity.ok(new TranscribeResponse(
                false, "BROWSER_WEB_SPEECH", "", request.languageCode(),
                result.errorMessage()
        ));
    }

    @PostMapping("/synthesize")
    public ResponseEntity<SynthesizeResponse> synthesize(@Valid @RequestBody SynthesizeRequest request) {
        BhashiniService.BhashiniResult result = bhashiniService.synthesize(
                request.text(), request.languageCode(), request.gender());

        if (result.success()) {
            return ResponseEntity.ok(new SynthesizeResponse(
                    true, "BHASHINI_TTS", result.output(), "audio/wav",
                    request.languageCode(), "Synthesized via BHASHINI TTS."
            ));
        }

        return ResponseEntity.ok(new SynthesizeResponse(
                false, "BROWSER_SPEECH_SYNTHESIS", null, null,
                request.languageCode(), result.errorMessage()
        ));
    }
}
