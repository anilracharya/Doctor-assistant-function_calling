package com.doctorassistant;

import com.doctorassistant.dao.DoctorDAO;
import com.doctorassistant.dao.PatientDAO;
import com.doctorassistant.dao.AppointmentDAO;
import com.genaipeople.openai.Chat;
import com.genaipeople.openai.Role;
import com.genaipeople.openai.message.Content;
import com.genaipeople.openai.message.Message;
import com.genaipeople.openai.message.content.TextContent;
import com.genaipeople.openai.text.ChatRequest;
import com.genaipeople.openai.text.ChatResponse;
import com.genaipeople.openai.tool.Function;
import com.genaipeople.openai.response.ToolCall;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.genaipeople.openai.tool.Tool;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public class OpenAIClient {
    private static DoctorDAO doctorDAO;
    // TODO: to be implemented/used later
    private static PatientDAO patientDAO;
    private static AppointmentDAO appointmentDAO;
    private static final Chat chat = new Chat(System.getenv("OPENAI_TOKEN"));

    public static void setDAOs(DoctorDAO d, PatientDAO p, AppointmentDAO a) {
        doctorDAO = d;
        patientDAO = p;
        appointmentDAO = a;
    }

    public static String processUserMessage(String userInput, List<Message> messages) {
        messages.add(new Message(userInput, Role.user));

        // -------------------------
        // Tool: bookAppointment
        // -------------------------
        Function bookAppointmentFn = new Function();
        bookAppointmentFn.setName("bookAppointment");
        bookAppointmentFn.setDescription("Book an appointment with a doctor");
        bookAppointmentFn.addParameter(String.class, "doctorName", "Doctor's full name (exact DB name)", null, true);
        bookAppointmentFn.addParameter(String.class, "patientName", "Patient's full name", null, true);
        bookAppointmentFn.addParameter(String.class, "date", "Date in YYYY-MM-DD", null, true);
        bookAppointmentFn.addParameter(String.class, "time", "Time in HH:MM (24h)", null, true);

        // -------------------------
        // Tool: suggestDoctor
        // -------------------------
        Function suggestDoctorFn = new Function();
        suggestDoctorFn.setName("suggestDoctor");
        suggestDoctorFn.setDescription("Suggest an appropriate doctor based on specialty");
        suggestDoctorFn.addParameter(String.class, "specialty", "Medical specialty (e.g., Dermatology, ENT, Pediatrics)", null, true);

        // -------------------------
        // Tool: checkAppointmentClash
        // -------------------------
        Function clashFn = new Function();
        clashFn.setName("checkAppointmentClash");
        clashFn.setDescription("Check if a doctor already has an appointment for the given date and time.");
        clashFn.addParameter(String.class, "doctorName", "Doctor's full name (exact DB name)", null, true);
        clashFn.addParameter(String.class, "date", "Date in YYYY-MM-DD", null, true);
        clashFn.addParameter(String.class, "time", "Time in HH:MM (24h)", null, true);

        List<Tool> tools = List.of(
                bookAppointmentFn,
                suggestDoctorFn,
                clashFn
        );

        try {
            // ---- MULTI-ROUND TOOL LOOP ----
            final int MAX_TOOL_ROUNDS = 6; // safety cap
            ObjectMapper mapper = new ObjectMapper();

            for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
                ChatRequest req = new ChatRequest(messages, "gpt-3.5-turbo");
                req.setTools(tools);
                req.setToolChoice("auto");

                CompletableFuture<ChatResponse> future = chat.complete(req);
                ChatResponse resp = future.get();
                System.out.println("OpenAI RAW RESPONSE: " + resp);

                var choice = resp.getChoices().get(0);
                Message assistantMsg = choice.getMessage();
                System.out.println("---- ASSISTANT MSG AS JSON ----");
                System.out.println(mapper.writerWithDefaultPrettyPrinter().writeValueAsString(assistantMsg));

                // Always append the assistant message to history
                messages.add(assistantMsg);

                List<ToolCall> toolCalls = assistantMsg.getToolCalls();

                // If no tool calls, return final natural-language text (if any)
                if (toolCalls == null || toolCalls.isEmpty()) {
                    Content content = assistantMsg.getContent();
                    if (content instanceof TextContent) {
                        return ((TextContent) content).getContent();
                    }
                    return "[No response]";
                }

                // Ensure each tool_call has JSON string 'arguments' (SDK quirk)
                ObjectMapper om = new ObjectMapper();
                for (ToolCall call : toolCalls) {
                    com.genaipeople.openai.response.Function fn = call.getFunction();
                    Map<String, Object> params = fn.getParameters();
                    if (params != null && !params.isEmpty()) {
                        fn.setArguments(om.writeValueAsString(params));
                    } else {
                        fn.setArguments("{}");
                    }
                }

                // Execute each tool call and push a tool response message
                for (ToolCall call : toolCalls) {
                    String functionName = call.getFunction().getName();
                    Map<String, Object> params = call.getFunction().getParameters();
                    String toolCallId = call.getId();

                    String toolResult;
                    switch (functionName) {
                        case "bookAppointment": {
                            // Normalize inputs before DAO
                            String doctorNameRaw = str(params, "doctorName");
                            String doctorName = toDbDoctorName(doctorNameRaw);
                            String patientName = str(params, "patientName");
                            String date = resolveDate(userInput, str(params, "date"));
                            String time = toHHmm(str(params, "time"));
                            System.out.printf("[DEBUG] normalized -> doctor=%s, date=%s, time=%s%n",
                            doctorName, date, time);

                            // HARD GUARANTEE: perform a clash check server-side
                            Boolean taken = isSlotTaken(doctorName, date, time);
                            if (taken == null) {
                                toolResult = "UNKNOWN: clash-check not supported in DAO.";
                            } else if (taken) {
                                toolResult = "CONFLICT: That slot is already booked for " + displayDoctorName(doctorName)
                                        + " on " + date + " at " + time + ".";
                            } else {
                                toolResult = bookAppointment(doctorName, patientName, date, time);
                            }
                            messages.add(new ToolResponseMessage(toolResult, functionName, toolCallId));
                            break;
                        }
                        case "suggestDoctor": {
                            String specialtyRaw = str(params, "specialty");
                            String specialty = normalizeSpecialty(specialtyRaw);
                            toolResult = suggestDoctor(specialty);
                            messages.add(new ToolResponseMessage(toolResult, functionName, toolCallId));
                            break;
                        }
                        case "checkAppointmentClash": {
                            // Normalize inputs before DAO
                            String doctorName = toDbDoctorName(str(params, "doctorName"));
                            String date = resolveDate(userInput, str(params, "date"));
                            String time = toHHmm(str(params, "time"));
                            System.out.printf("[DEBUG] normalized -> doctor=%s, date=%s, time=%s%n",
                            doctorName, date, time);

                            Boolean taken = isSlotTaken(doctorName, date, time);
                            if (taken == null) {
                                toolResult = "UNKNOWN: clash-check not supported in DAO.";
                            } else if (taken) {
                                toolResult = "TAKEN";
                            } else {
                                toolResult = "FREE";
                            }
                            messages.add(new ToolResponseMessage(toolResult, functionName, toolCallId));
                            break;
                        }
                        default: {
                            toolResult = "Unknown function: " + functionName;
                            messages.add(new ToolResponseMessage(toolResult, functionName, toolCallId));
                        }
                    }
                }

                // Loop continues: the next iteration sends the updated messages (now including tool responses)
                System.out.println("---- END OF TOOL ROUND " + (round + 1) + " ----");
            }

            // If we ever exit the loop without a plain text assistant message:
            return "[No response]";

        } catch (Exception e) {
            e.printStackTrace();
            return "Error: " + e.getMessage();
        }
    }

    // -----------------------
    // Helpers / Business logic
    // -----------------------

    private static String str(Map<String, Object> map, String key) {
        if (map == null) return "";
        Object v = map.get(key);
        return v == null ? "" : v.toString();
    }

    private static String normalizeSpecialty(String s) {
        if (s == null) return "";
        String x = s.trim().toLowerCase();
        // map common variants to your DB’s canonical values
        if (x.startsWith("dermatolog")) return "Dermatology";          // dermatologist, dermatology
        if (x.contains("ent"))          return "ENT";                   // ent, ent specialist
        if (x.startsWith("orthop"))     return "Orthopedic Surgeon";    // orthopedics, orthopedic, orthopedic surgeon
        if (x.startsWith("cardio"))     return "Cardiology";
        if (x.startsWith("pediat"))     return "Pediatrics";
        return s.trim();
    }

    private static String displayDoctorName(String nameFromDb) {
        if (nameFromDb == null) return "";
        String n = nameFromDb.trim();
        if (n.toLowerCase().startsWith("dr.")) return n;   // DB already has prefix
        return "Dr. " + n;
    }

    /**
     * Convert "Dr. Name" → "Name" for DAO keys.
     */
private static String toDbDoctorName(String name) {
    if (name == null) return null;
    String n = name.trim();
    if (n.isEmpty()) return n;
    // Strip any variant of "dr"/"Dr"/"DR" with optional dot/space, then re-apply canonical "Dr. "
    n = n.replaceFirst("^(?i)dr\\.?\\s*", "");
    return "Dr. " + n;
}


    /**
     * If user wrote "today"/"tomorrow", resolve to actual local date.
     * If model gave a past-year ISO date, snap to current year (same MM-dd); if still < today, bump a year.
     */
    private static String resolveDate(String userUtterance, String modelDateISO) {
        String u = (userUtterance == null ? "" : userUtterance).toLowerCase();
        if (u.contains("tomorrow")) return java.time.LocalDate.now(java.time.ZoneId.systemDefault()).plusDays(1).toString();
        if (u.contains("today"))    return java.time.LocalDate.now(java.time.ZoneId.systemDefault()).toString();
        try {
            java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.systemDefault());
            java.time.LocalDate d = java.time.LocalDate.parse(modelDateISO);
            // If clearly in the past year(s), correct to current year
            if (d.isBefore(today.minusDays(1))) {
                java.time.LocalDate corrected = java.time.LocalDate.of(today.getYear(), d.getMonth(), d.getDayOfMonth());
                if (corrected.isBefore(today)) corrected = corrected.plusYears(1);
                return corrected.toString();
            }
            return d.toString();
        } catch (Exception ignore) {
            return modelDateISO; // leave as-is if not parseable
        }
    }

    /**
     * Normalize "3 PM", "3:00 PM", etc. → "15:00"
     */
    private static String toHHmm(String t) {
        if (t == null || t.isBlank()) return t;
        String s = t.trim().toUpperCase();
        try {
            if (s.matches("\\d{2}:\\d{2}")) return s;
            if (s.matches("\\d{1,2}:\\d{2}\\s*(AM|PM)")) {
                java.time.format.DateTimeFormatter in = java.time.format.DateTimeFormatter.ofPattern("h:mm a");
                java.time.LocalTime lt = java.time.LocalTime.parse(s.replaceAll("\\s+"," "), in);
                return lt.toString().substring(0,5);
            }
            if (s.matches("\\d{1,2}\\s*(AM|PM)")) {
                java.time.format.DateTimeFormatter in = java.time.format.DateTimeFormatter.ofPattern("h a");
                java.time.LocalTime lt = java.time.LocalTime.parse(s.replaceAll("\\s+"," "), in);
                return lt.toString().substring(0,5);
            }
        } catch (Exception ignore) {}
        return t;
    }

    /**
     * Server-side check for slot clash.
     * If AppointmentDAO is absent, returns null (unknown).
     * Otherwise returns TRUE if the slot is TAKEN, FALSE if FREE.
     */
private static Boolean isSlotTaken(String doctor, String date, String time) {
    String dbDoctor = toDbDoctorName(doctor);
    Boolean available = appointmentDAO.isSlotAvailable(dbDoctor, date, time);

    // 🔍 Debug log
    System.out.println("[DEBUG] DAO.isSlotAvailable doctor=" + dbDoctor +
                       " date=" + date + " time=" + time +
                       " -> available=" + available);

    return (available == null) ? null : !available; // true = TAKEN, false = FREE
}


    // DAO logic for booking (kept same, but now invoked only after clash check)
private static String bookAppointment(String doctor, String patient, String date, String time) {
    if (appointmentDAO == null) return "Error: AppointmentDAO not set!";
    String dbDoctor = toDbDoctorName(doctor);
    boolean booked = appointmentDAO.bookAppointment(dbDoctor, patient, date, time);

    // 🔍 Debug log
    System.out.println("[DEBUG] DAO.bookAppointment doctor=" + dbDoctor +
                       " patient=" + patient +
                       " date=" + date + " time=" + time +
                       " -> booked=" + booked);

    if (booked) {
        return String.format("Booked appointment for %s with %s on %s at %s.",
                patient, displayDoctorName(dbDoctor), date, time);
    } else {
        return "Failed to book appointment. Please try again or choose another slot.";
    }
}



    // DAO logic for doctor suggestion (fixed Dr. Dr.)
    private static String suggestDoctor(String specialty) {
        if (doctorDAO == null) return "Error: DoctorDAO not set!";
        Doctor doc = doctorDAO.findFirstBySpecialty(specialty);
        if (doc != null) {
            return String.format(
                    "I suggest %s (Specialty: %s). Would you like to book an appointment?",
                    displayDoctorName(doc.getName()), doc.getSpecialty()
            );
        } else {
            List<Doctor> docs = doctorDAO.findBySpecialtyContains(specialty);
            if (!docs.isEmpty()) {
                StringBuilder sb = new StringBuilder("Available doctors:\n");
                for (Doctor d : docs) {
                    sb.append("- ").append(displayDoctorName(d.getName()))
                      .append(" (").append(d.getSpecialty()).append(")\n");
                }
                sb.append("Would you like to book with any of them?");
                return sb.toString();
            }
            return "Sorry, no doctor found for that specialty.";
        }
    }

    
}
