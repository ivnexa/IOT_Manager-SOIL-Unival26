/*
 * ============================================================================
 *  IOT Manager - ESP8266 Soil Moisture & Water Pump Controller
 * ============================================================================
 *
 *  Board package (Arduino IDE -> Boards Manager):
 *    - esp8266 by ESP8266 Community (tested with core 3.x)
 *    - Board: NodeMCU 1.0 (ESP-12E Module) or LOLIN(WEMOS) D1 mini
 *
 *  Library (Arduino IDE Library Manager):
 *    - "Firebase Arduino Client Library for ESP8266 and ESP32" by Mobizt
 *      (v4.x, provides Firebase_ESP_Client.h)
 *    - ArduinoJson by Benoit Blanchon (v7.x)
 *
 *  Wiring (default):
 *    - Capacitive soil moisture sensor AO -> A0 (10-bit ADC, 0..1023)
 *    - Relay / MOSFET signal              -> D1 / GPIO5 (active LOW by default)
 *
 *  IMPORTANT (ESP8266 ADC):
 *    A0 accepts 0..1.0 V on a bare ESP-12/ESP-01 module. NodeMCU and Wemos D1
 *    boards already have an on-board divider so A0 accepts 0..3.3 V. Power the
 *    capacitive sensor from 3.3 V and never feed more than the board allows.
 *
 *  Sesuaikan WiFi, kredensial Firebase, DEVICE_ID, dan nilai kalibrasi ADC
 *  sebelum upload.
 *
 *  The ESP8266 is the authoritative controller:
 *    - it runs automatic watering locally, even if the Android app is closed
 *    - it enforces sensor validity and maximum pump duration
 *    - it acknowledges every manual command written by the app
 *
 *  Firebase layout (must stay consistent with the Android app):
 *    /devices/{DEVICE_ID}/telemetry/{soilMoisture, rawSensor, pumpStatus,
 *                                   lastUpdate, deviceOnline, sensorValid,
 *                                   protectionActive}
 *    /devices/{DEVICE_ID}/control/{mode, manualPumpCommand, command, commandAck}
 *    /devices/{DEVICE_ID}/settings/{dryThreshold, wetThreshold,
 *                                   maxPumpDuration, sensorInterval}
 *    /devices/{DEVICE_ID}/status/{protectionActive, protectionReason,
 *                                 sensorValid, lastPumpEvent, pumpOnSince}
 *    /history/{DEVICE_ID}/sensor/{t_<epochMs>}/...
 *    /history/{DEVICE_ID}/pump/{p_<epochMs>}/...
 */

#include <Arduino.h>
#include <ESP8266WiFi.h>
#include <Firebase_ESP_Client.h>
#include <ArduinoJson.h>
#include <time.h>

#include "addons/TokenHelper.h"   // token status logs (optional but useful)

// ---------------------------------------------------------------------------
// 1. CONFIGURATION - GANTI DENGAN NILAI PROYEK ANDA
// ---------------------------------------------------------------------------
#define WIFI_SSID       "vivo_1820"
#define WIFI_PASSWORD   "04050504"

#define API_KEY         "AIzaSyAlXrz-nKNpT5RmvuXzN_qGllP8zaiAd3M"   // Firebase Web API key
#define USER_EMAIL      "ivangenta18@gmail.com"                      // Firebase Auth user
#define USER_PASSWORD   "123456"                               // Firebase Auth password
#define DATABASE_URL    "https://iot-2026-1-default-rtdb.asia-southeast1.firebasedatabase.app/"

#define DEVICE_ID       "esp8266_001"   // samakan dengan AppConstants.DEVICE_ID

// ---------------------------------------------------------------------------
// 2. HARDWARE CONFIGURATION
// ---------------------------------------------------------------------------
#define SOIL_PIN              A0
#define RELAY_PIN             4        // D2 = GPIO4 (aman, bukan pin boot)
#define LED_PIN               0
#define RELAY_ACTIVE_LOW      true

#if RELAY_ACTIVE_LOW
  #define RELAY_ON_LEVEL      LOW
  #define RELAY_OFF_LEVEL     HIGH
#else
  #define RELAY_ON_LEVEL      HIGH
  #define RELAY_OFF_LEVEL     LOW
#endif

// Calibration: ADC value in dry air and in a glass of water.
// ESP8266 ADC is 10-bit (0..1023). Capacitive sensors usually give a HIGHER
// ADC value when dry.
#define ADC_DRY               0
#define ADC_WET               900
#define SENSOR_MIN_VALID_ADC  5
#define SENSOR_MAX_VALID_ADC  1022

// Safety behaviour
#define PROTECTION_COOLDOWN_MS       (5UL * 60UL * 1000UL)
#define SENSOR_HISTORY_INTERVAL_MS   (60UL * 1000UL)
#define HEARTBEAT_INTERVAL_MS        (5UL * 1000UL)
#define SETTINGS_REFRESH_MS          (30UL * 1000UL)
#define CONTROL_REFRESH_MS           (1000UL)

// ---------------------------------------------------------------------------
// 3. FIREBASE CLIENT OBJECTS (Firebase_ESP_Client legacy API)
// ---------------------------------------------------------------------------
FirebaseData fbdo;
FirebaseAuth auth;
FirebaseConfig config;

bool firebaseReady() {
  return WiFi.status() == WL_CONNECTED && Firebase.ready();
}

bool writeFirebaseJson(const String &path, const String &payload) {
  if (!firebaseReady()) return false;
  FirebaseJson json;
  json.setJsonData(payload);
  bool ok = Firebase.RTDB.setJSON(&fbdo, path.c_str(), &json);
  if (!ok) Serial.printf("[Firebase] setJSON failed: %s\n", fbdo.errorReason().c_str());
  return ok;
}

bool readFirebaseJson(const String &path, String &payload) {
  if (!firebaseReady()) return false;
  FirebaseJson json;
  if (!Firebase.RTDB.getJSON(&fbdo, path.c_str(), &json)) {
    Serial.printf("[Firebase] getJSON failed: %s\n", fbdo.errorReason().c_str());
    return false;
  }
  json.toString(payload, true);
  return true;
}

// ---------------------------------------------------------------------------
// 4. RUNTIME STATE
// ---------------------------------------------------------------------------
enum PumpMode { MODE_AUTO, MODE_MANUAL };

struct DeviceSettings {
  int dryThreshold = 30;      // percent
  int wetThreshold = 60;      // percent
  int maxPumpDuration = 30;   // minutes
  int sensorInterval = 5;     // seconds
};

DeviceSettings settings;
PumpMode mode = MODE_AUTO;
bool manualPumpCommand = false;

// Pengaman pompa manual ketika tanah mencapai batas basah
bool manualWetCutoff = false;

bool pumpOn = false;
unsigned long pumpOnAtMs = 0;
uint64_t pumpOnSinceEpoch = 0;
uint64_t lastPumpEventEpoch = 0;

bool sensorValid = true;
bool maxDurationLatch = false;
unsigned long maxDurationLatchAtMs = 0;

float lastMoisture = 0.0f;
int lastRawSensor = 0;
bool lastReadingValid = false;

String lastCommandId = "";

unsigned long lastSensorReadMs = 0;
unsigned long lastHistoryMs = 0;
unsigned long lastHeartbeatMs = 0;
unsigned long lastSettingsRefreshMs = 0;
unsigned long lastControlRefreshMs = 0;
unsigned long lastWifiRetryMs = 0;

// ---------------------------------------------------------------------------
// 5. HELPERS
// ---------------------------------------------------------------------------
String devicePath(const String &suffix) {
  return String("/devices/") + DEVICE_ID + suffix;
}

String historyPath(const String &kind) {
  return String("/history/") + DEVICE_ID + "/" + kind;
}

uint64_t epochMillis() {
  time_t now = time(nullptr);
  if (now < 1700000000) return 0; // NTP not synchronised yet
  return (uint64_t)now * 1000ULL + (uint64_t)(millis() % 1000UL);
}

bool networkReady() {
  return firebaseReady();
}

String protectionState() {
  if (!sensorValid) return "SENSOR_INVALID";
  if (maxDurationLatch) return "MAX_DURATION";
  return "";
}

bool protectionActive() {
  return protectionState().length() > 0;
}

void connectWifi() {
  if (WiFi.status() == WL_CONNECTED) return;

  if (millis() - lastWifiRetryMs < 10000UL) return;
  lastWifiRetryMs = millis();

  Serial.print("[WiFi] Connecting to ");
  Serial.println(WIFI_SSID);
  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);

  unsigned long start = millis();
  while (WiFi.status() != WL_CONNECTED && millis() - start < 15000UL) {
    delay(300);
    Serial.print(".");
  }
  Serial.println();
  if (WiFi.status() == WL_CONNECTED) {
    Serial.print("[WiFi] Connected, IP: ");
    Serial.println(WiFi.localIP());
  } else {
    Serial.println("[WiFi] Not connected, local automation keeps running.");
  }
}

void syncTime() {
  configTime(0, 0, "pool.ntp.org", "time.google.com", "time.cloudflare.com");
  Serial.print("[NTP] Synchronising");
  for (int i = 0; i < 30; i++) {
    if (time(nullptr) > 1700000000) {
      Serial.println(" OK");
      return;
    }
    Serial.print(".");
    delay(500);
  }
  Serial.println(" FAILED (history timestamps disabled until NTP works)");
}

// ---------------------------------------------------------------------------
// 6. FIREBASE WRITERS
// ---------------------------------------------------------------------------
void writeStatus() {
  if (!networkReady()) return;

  JsonDocument doc;
  doc["protectionActive"] = protectionActive();
  doc["protectionReason"] = protectionState();
  doc["sensorValid"] = sensorValid;
  doc["lastPumpEvent"] = lastPumpEventEpoch;
  doc["pumpOnSince"] = pumpOnSinceEpoch;

  String payload;
  serializeJson(doc, payload);
  writeFirebaseJson(devicePath("/status"), payload);
}

void writeTelemetry() {
  if (!networkReady()) return;

  JsonDocument doc;
  doc["soilMoisture"] = lastMoisture;
  doc["rawSensor"] = lastRawSensor;
  doc["pumpStatus"] = pumpOn;
  doc["lastUpdate"] = epochMillis();
  doc["deviceOnline"] = true;
  doc["sensorValid"] = sensorValid;
  doc["protectionActive"] = protectionActive();

  String payload;
  serializeJson(doc, payload);
  writeFirebaseJson(devicePath("/telemetry"), payload);
}

void writeHeartbeat() {
  // setJSON sends a PUT, so always write the complete telemetry node. Writing
  // only lastUpdate/deviceOnline would erase soilMoisture on Firebase RTDB.
  writeTelemetry();
}

void writeAck(const String &commandId, bool success, const String &message) {
  if (!networkReady()) return;

  JsonDocument doc;
  doc["id"] = commandId;
  doc["success"] = success;
  doc["executedAt"] = epochMillis();
  doc["message"] = message;

  String payload;
  serializeJson(doc, payload);
  writeFirebaseJson(devicePath("/control/commandAck"), payload);
  Firebase.RTDB.setString(&fbdo, devicePath("/control/command/status").c_str(),
                         success ? "DONE" : "REJECTED");
}

void writePumpHistory(const char *event, uint64_t durationSeconds,
                      const char *reason, uint64_t timestamp) {
  if (!networkReady() || timestamp == 0) return;

  char key[40];
  snprintf(key, sizeof(key), "p_%llu", (unsigned long long)timestamp);
  String path = historyPath("pump") + "/" + String(key);

  JsonDocument doc;
  doc["timestamp"] = timestamp;
  doc["event"] = event;
  doc["mode"] = (mode == MODE_MANUAL) ? "MANUAL" : "AUTO";
  doc["durationSeconds"] = durationSeconds;
  doc["reason"] = reason;

  String payload;
  serializeJson(doc, payload);
  writeFirebaseJson(path, payload);
}

void writeSensorHistory(uint64_t timestamp) {
  if (!networkReady() || timestamp == 0 || !lastReadingValid) return;

  char key[40];
  snprintf(key, sizeof(key), "t_%llu", (unsigned long long)timestamp);
  String path = historyPath("sensor") + "/" + String(key);

  JsonDocument doc;
  doc["timestamp"] = timestamp;
  doc["soilMoisture"] = lastMoisture;
  doc["rawSensor"] = lastRawSensor;

  String payload;
  serializeJson(doc, payload);
  writeFirebaseJson(path, payload);
}

// ---------------------------------------------------------------------------
// 7. ACTUATOR & PROTECTION
// ---------------------------------------------------------------------------
void updatePumpLED() {
  digitalWrite(LED_PIN, pumpOn ? HIGH : LOW);
}

void setPump(bool on, const char *reason) {
  if (pumpOn == on) return;

  unsigned long nowMs = millis();
  uint64_t nowEpoch = epochMillis();
  uint64_t durationSeconds = 0;

  if (!on && pumpOn && pumpOnAtMs > 0 && nowMs >= pumpOnAtMs) {
    durationSeconds = (nowMs - pumpOnAtMs) / 1000UL;
  }

  pumpOn = on;

  digitalWrite(
      RELAY_PIN,
      on ? RELAY_ON_LEVEL : RELAY_OFF_LEVEL
  );

updatePumpLED();

  if (on) {
    pumpOnAtMs = nowMs;
    pumpOnSinceEpoch = nowEpoch;
    Serial.printf("[PUMP] ON (%s)\n", reason);
  } else {
    pumpOnAtMs = 0;
    pumpOnSinceEpoch = 0;
    lastPumpEventEpoch = nowEpoch;
    Serial.printf("[PUMP] OFF (%s), duration=%llu s\n",
                  reason, (unsigned long long)durationSeconds);
  }

  writePumpHistory(on ? "ON" : "OFF", durationSeconds, reason, nowEpoch);
  writeStatus();
}

void checkMaximumDuration() {
  if (pumpOn && pumpOnAtMs > 0 &&
      millis() - pumpOnAtMs >= (unsigned long)settings.maxPumpDuration * 60000UL) {
    maxDurationLatch = true;
    maxDurationLatchAtMs = millis();
    Serial.println("[PROTECTION] Pump maximum duration reached.");
    setPump(false, "MAX_DURATION");
    writeStatus();
  }

  // Cooldown is wrap-safe: compare elapsed time instead of absolute millis().
  if (maxDurationLatch &&
      millis() - maxDurationLatchAtMs >= PROTECTION_COOLDOWN_MS) {
    maxDurationLatch = false;
    writeStatus();
  }
}

bool measureSoil(float &moisturePercent, int &rawValue, bool &valid) {
  long sum = 0;
  for (int i = 0; i < 10; i++) {
    sum += analogRead(SOIL_PIN);
    delay(5);
  }

  rawValue = (int)(sum / 10);
  valid = rawValue >= SENSOR_MIN_VALID_ADC && rawValue <= SENSOR_MAX_VALID_ADC;

  if (!valid) {
    moisturePercent = 0.0f;
    return false;
  }

  int span = ADC_DRY - ADC_WET;
  if (span == 0) span = 1;
  moisturePercent = (float)(ADC_DRY - rawValue) * 100.0f / (float)span;
  moisturePercent = constrain(moisturePercent, 0.0f, 100.0f);
  return true;
}

// ---------------------------------------------------------------------------
// 8. FIREBASE READERS / COMMAND HANDLING
// ---------------------------------------------------------------------------
void readSettings() {
  if (!networkReady()) return;

  String json;
  if (!readFirebaseJson(devicePath("/settings"), json)) return;

  JsonDocument doc;
  if (deserializeJson(doc, json) || !doc.is<JsonObject>()) return;

  int dry = doc["dryThreshold"] | settings.dryThreshold;
  int wet = doc["wetThreshold"] | settings.wetThreshold;
  int maxDuration = doc["maxPumpDuration"] | settings.maxPumpDuration;
  int interval = doc["sensorInterval"] | settings.sensorInterval;

  settings.dryThreshold = constrain(dry, 0, 100);
  settings.wetThreshold = constrain(wet, 0, 100);
  if (settings.wetThreshold <= settings.dryThreshold) {
    settings.wetThreshold = min(100, settings.dryThreshold + 1);
  }
  settings.maxPumpDuration = constrain(maxDuration, 1, 120);
  settings.sensorInterval = constrain(interval, 2, 3600);
}

void handleCommand(const String &commandId, bool targetPumpOn) {
  Serial.printf("[CMD] %s -> %s\n", commandId.c_str(), targetPumpOn ? "ON" : "OFF");

  bool success = true;
  String message = "OK";

  if (protectionActive()) {
    success = false;
    message = protectionState();
    if (pumpOn) setPump(false, "PROTECTION");
  } else {
    mode = MODE_MANUAL;
    setPump(targetPumpOn, "MANUAL_COMMAND");
  }

  writeAck(commandId, success, message);
  writeStatus();
}

void readControl() {
  if (!networkReady()) return;

  String json;
  if (!readFirebaseJson(devicePath("/control"), json)) return;

  JsonDocument doc;
  if (deserializeJson(doc, json) || !doc.is<JsonObject>()) return;

  String modeValue = doc["mode"] | "AUTO";
  mode = (modeValue == "MANUAL") ? MODE_MANUAL : MODE_AUTO;
  manualPumpCommand = doc["manualPumpCommand"] | false;

  JsonObject command = doc["command"].as<JsonObject>();
  if (!command.isNull()) {
    String commandId = command["id"] | "";
    bool targetPumpOn = command["pumpOn"] | false;
    String commandStatus = command["status"] | "";

    String ackId = "";
    JsonObject ack = doc["commandAck"].as<JsonObject>();
    if (!ack.isNull()) ackId = ack["id"] | "";

    if (commandId.length() > 0 && commandId != lastCommandId) {
      lastCommandId = commandId;

      // After a reboot the last command is still stored in Firebase. Do not
      // execute it again if it was already acknowledged or completed.
      bool alreadyHandled = (commandStatus == "DONE" ||
                             commandStatus == "REJECTED" ||
                             commandId == ackId);
      if (!alreadyHandled) {
        handleCommand(commandId, targetPumpOn);
      }
    }
  }
}

// ---------------------------------------------------------------------------
// 9. AUTOMATION
// ---------------------------------------------------------------------------
void applyAutomation(float moisture) {
  // ================= MODE OTOMATIS =================
  if (mode == MODE_AUTO) {
    if (protectionActive()) {
      if (pumpOn) {
        setPump(false, "PROTECTION");
      }
      return;
    }

    // Pengaman batas basah
    if (pumpOn &&
        moisture >= (float)settings.wetThreshold) {
      setPump(false, "AUTO_WET");
    }

    // Pompa menyala jika tanah kering
    else if (!pumpOn &&
             moisture <= (float)settings.dryThreshold) {
      setPump(true, "AUTO_DRY");
    }
  }

  // ================= MODE MANUAL =================
  else {
    // Pengaman jika terjadi masalah sensor atau durasi
    if (protectionActive()) {
      if (pumpOn) {
        setPump(false, "PROTECTION");
      }
      return;
    }

    // Jika kelembapan mencapai batas basah,
    // kunci pompa agar tidak menyala kembali.
    if (moisture >= (float)settings.wetThreshold) {
      if (pumpOn) {
        setPump(false, "MANUAL_WET");
      }

      manualWetCutoff = true;
    }

    // Perintah OFF dari aplikasi mereset pengaman.
    if (!manualPumpCommand) {
      manualWetCutoff = false;
    }

    // Pompa hanya bisa menyala jika:
    // 1. Perintah manual ON
    // 2. Belum mencapai batas basah
    // 3. Tidak ada pengaman aktif
    bool desired =
        manualPumpCommand &&
        !manualWetCutoff &&
        !protectionActive();

    if (desired != pumpOn) {
      setPump(
          desired,
          desired ? "MANUAL_ON" : "MANUAL_OFF"
      );
    }
  }
}

// ---------------------------------------------------------------------------
// 10. SETUP & LOOP
// ---------------------------------------------------------------------------
void setup() {
  Serial.begin(115200);
  delay(200);

  pinMode(RELAY_PIN, OUTPUT);
  digitalWrite(RELAY_PIN, RELAY_OFF_LEVEL);

  pinMode(LED_PIN, OUTPUT);
  digitalWrite(LED_PIN, LOW);

  Serial.println();
  Serial.println("==============================================");
  Serial.println(" IOT Manager - ESP8266 Soil Moisture Controller");
  Serial.println("==============================================");

  WiFi.persistent(false);

  connectWifi();
  syncTime();

  Serial.println("[Firebase] Initialising...");
  config.api_key = API_KEY;
  config.database_url = DATABASE_URL;
  auth.user.email = USER_EMAIL;
  auth.user.password = USER_PASSWORD;
  config.token_status_callback = tokenStatusCallback;
  config.timeout.serverResponse = 10 * 1000;
  config.timeout.socketConnection = 10 * 1000;
  Firebase.reconnectWiFi(true);
  fbdo.setBSSLBufferSize(4096, 1024); // ESP8266: enough for Google TLS chain
  fbdo.setResponseSize(2048);
  Firebase.begin(&config, &auth);

  unsigned long start = millis();
  while (!Firebase.ready() && millis() - start < 30000UL) {
    delay(100);
  }
  if (Firebase.ready()) {
    Serial.println("[Firebase] Authenticated and ready.");
  } else {
    Serial.println("[Firebase] Not ready. Local automation will start anyway.");
  }

  writeStatus();
}

void loop() {
  connectWifi();

  unsigned long nowMs = millis();

  // Read control every second so manual commands are picked up quickly.
  if (nowMs - lastControlRefreshMs >= CONTROL_REFRESH_MS) {
    lastControlRefreshMs = nowMs;
    readControl();
  }

  // Refresh settings periodically.
  if (nowMs - lastSettingsRefreshMs >= SETTINGS_REFRESH_MS) {
    lastSettingsRefreshMs = nowMs;
    readSettings();
  }

  // Maximum duration protection is checked continuously.
  checkMaximumDuration();

  // Sensor reading at the configured interval.
  bool intervalElapsed =
      nowMs - lastSensorReadMs >= (unsigned long)settings.sensorInterval * 1000UL;
  if (intervalElapsed) {
    lastSensorReadMs = nowMs;

    float moisture = 0.0f;
    int raw = 0;
    bool valid = false;
    measureSoil(moisture, raw, valid);

    lastMoisture = moisture;
    lastRawSensor = raw;
    lastReadingValid = valid;
    sensorValid = valid;

    if (!valid && pumpOn) {
      setPump(false, "SENSOR_INVALID");
    }

    Serial.printf("[SOIL] raw=%d moisture=%.1f%% valid=%s protection=%s heap=%u\n",
                  raw, moisture, valid ? "yes" : "no",
                  protectionState().length() ? protectionState().c_str() : "none",
                  ESP.getFreeHeap());

    applyAutomation(moisture);
    writeTelemetry();

    if (valid && nowMs - lastHistoryMs >= SENSOR_HISTORY_INTERVAL_MS) {
      lastHistoryMs = nowMs;
      writeSensorHistory(epochMillis());
    }
  }

  // Heartbeat keeps the app's online calculation alive even when the sensor
  // interval is long (the app never relies on the deviceOnline boolean).
  if (nowMs - lastHeartbeatMs >= HEARTBEAT_INTERVAL_MS) {
    lastHeartbeatMs = nowMs;
    writeHeartbeat();
  }

  delay(20);
}
