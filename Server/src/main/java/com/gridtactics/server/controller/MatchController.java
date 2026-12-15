package com.gridtactics.server.controller;

import com.gridtactics.server.service.RoomService;
import java.util.Map;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

/**
 * Card actions for a match that is already assigned.
 * Client sends /app/loadingComplete, /app/play, /app/draw, and /app/sync.
 */
@Controller
public class MatchController {

    private final RoomService roomService;

    public MatchController(RoomService roomService) {
        this.roomService = roomService;
    }

    @MessageMapping("/loadingComplete")
    public void loadingComplete(Map<String, Object> payload) {
        roomService.loadingComplete(
                text(payload, "roomId"),
                text(payload, "playerId"),
                text(payload, "streamKey"));
    }

    @MessageMapping("/play")
    public void play(Map<String, Object> payload) {
        roomService.play(
                text(payload, "roomId"),
                text(payload, "playerId"),
                text(payload, "streamKey"),
                text(payload, "color"),
                text(payload, "rank"),
                text(payload, "orderColor"));
    }

    @MessageMapping("/draw")
    public void draw(Map<String, Object> payload) {
        roomService.draw(
                text(payload, "roomId"),
                text(payload, "playerId"),
                text(payload, "streamKey"));
    }

    @MessageMapping("/sync")
    public void sync(Map<String, Object> payload) {
        roomService.sync(
                text(payload, "roomId"),
                text(payload, "playerId"),
                text(payload, "streamKey"));
    }

    private static String text(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            return "";
        }
        return String.valueOf(value).trim();
    }
}
