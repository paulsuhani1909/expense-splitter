package com.splitter;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.stream.Collectors;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Small helpers so integration tests read like the story they tell (sign up, make a group, add an expense). */
public final class TestApi {

    public record Person(Long id, String email, String token) {
        public String bearer() {
            return "Bearer " + token;
        }
    }

    private final MockMvc mvc;

    public TestApi(MockMvc mvc) {
        this.mvc = mvc;
    }

    public Person signup(String name, String email) throws Exception {
        String res = mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"email\":\"%s\",\"password\":\"password123\"}".formatted(name, email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(res, "$.user.id");
        String token = JsonPath.read(res, "$.accessToken");
        return new Person(id.longValue(), email, token);
    }

    public Long createGroup(Person owner, String name, Person... others) throws Exception {
        String res = mvc.perform(post("/api/v1/groups").header("Authorization", owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\"}".formatted(name)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long groupId = ((Integer) JsonPath.read(res, "$.id")).longValue();
        for (Person other : others) {
            mvc.perform(post("/api/v1/groups/" + groupId + "/members").header("Authorization", owner.bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"%s\"}".formatted(other.email())))
                    .andExpect(status().isOk());
        }
        return groupId;
    }

    /** An equal-split expense paid by {@code payer}, shared by the listed people. Returns the expense id. */
    public Long createExpense(Long groupId, Person payer, long amountPaise, String description, String date,
                               Person... participants) throws Exception {
        String ids = Arrays.stream(participants).map(p -> String.valueOf(p.id())).collect(Collectors.joining(","));
        String body = "{\"amountPaise\":%d,\"description\":\"%s\",\"splitType\":\"EQUAL\",\"expenseDate\":\"%s\",\"participantUserIds\":[%s]}"
                .formatted(amountPaise, description, date, ids);
        String res = mvc.perform(post("/api/v1/groups/" + groupId + "/expenses")
                        .header("Authorization", payer.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Integer) JsonPath.read(res, "$.id")).longValue();
    }
}
