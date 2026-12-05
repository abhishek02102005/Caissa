package com.caissa.engine;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MainTest {
    @Test
    void mainAnswersUciHandshakeOnStandardStreams() throws Exception {
        String commands = "uci\nisready\nquit\n";

        InputStream originalIn = System.in;
        PrintStream originalOut = System.out;

        ByteArrayOutputStream captured = new ByteArrayOutputStream();

        try {
            System.setIn(new ByteArrayInputStream(
                    commands.getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(
                    captured, true, StandardCharsets.UTF_8));

            Main.main(new String[0]);
        } finally {
            System.setIn(originalIn);
            System.setOut(originalOut);
        }

        String output = captured.toString(StandardCharsets.UTF_8);

        assertTrue(output.contains("id name Caissa"),
                "Missing id name line: " + output);
        assertTrue(output.contains("uciok"),
                "Missing uciok: " + output);
        assertTrue(output.contains("readyok"),
                "Missing readyok: " + output);
    }
}
