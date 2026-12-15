package com.epam.gymcrm.component;

import com.epam.gymcrm.support.RegisteredUser;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the steps of one scenario share: the users it registered, the caller's token, the last response and the last
 * workload record found. A new object for every scenario ({@code @ScenarioScope}), so the scenarios never see each
 * other's data.
 */
public class GymCrmScenarioState {

    private final Map<String, RegisteredUser> users = new LinkedHashMap<>();
    /** The value of the Authorization header of the caller; {@code null} means a guest without a token. */
    private String authorization;
    private MvcResult lastResponse;
    private WorkloadRecordReader recordReader;
    private ConsumerRecord<String, String> lastRecord;

    public void addUser(RegisteredUser user) {
        users.put(user.username(), user);
    }

    /** A user registered earlier in the scenario. */
    public RegisteredUser user(String username) {
        RegisteredUser user = users.get(username);
        if (user == null) {
            throw new IllegalStateException("The scenario has not registered " + username);
        }
        return user;
    }

    public Collection<RegisteredUser> users() {
        return users.values();
    }

    public String getAuthorization() {
        return authorization;
    }

    public void setAuthorization(String authorization) {
        this.authorization = authorization;
    }

    public MvcResult getLastResponse() {
        if (lastResponse == null) {
            throw new IllegalStateException("The scenario has not called the API yet");
        }
        return lastResponse;
    }

    public void setLastResponse(MvcResult lastResponse) {
        this.lastResponse = lastResponse;
    }

    public WorkloadRecordReader getRecordReader() {
        return recordReader;
    }

    public void setRecordReader(WorkloadRecordReader recordReader) {
        this.recordReader = recordReader;
    }

    public ConsumerRecord<String, String> getLastRecord() {
        if (lastRecord == null) {
            throw new IllegalStateException("The scenario has not found a workload record yet");
        }
        return lastRecord;
    }

    public void setLastRecord(ConsumerRecord<String, String> lastRecord) {
        this.lastRecord = lastRecord;
    }
}
