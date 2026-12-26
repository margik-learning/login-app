package com.example.loginapp.web;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Writes a JSON answer from inside Spring Security's handlers, where controllers are not involved. */
@Component
public class JsonWriter {
    private final JsonMapper mapper;

    public JsonWriter(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public void write(HttpServletResponse res, int status, Object body) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.setCharacterEncoding("UTF-8");
        mapper.writeValue(res.getOutputStream(), body);
    }
}
