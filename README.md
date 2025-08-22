# Doctor Assistant Chatbot

**Tech:** Java 17, Maven, SQLite3, OpenAI Completion API (function calling)

## Setup

1. Install Java 17+ and Maven
2. Set your OpenAI API key in `src/main/resources/application.properties`
3. Initialize the DB (run in project root):

   ```sh
   sqlite3 doctor.db < db/schema.sql
   ```

4. Build & Run:

   ```sh
   mvn clean install
   java -cp target/doctor-assistant-1.0-SNAPSHOT.jar com.doctorassistant.DoctorAssistant
   ```

## CLI Usage

- Type your message, get an answer.
- Type `exit` to quit.

## Where is my OpenAI key?

- `src/main/resources/application.properties`: `openai.api.key=sk-...`
