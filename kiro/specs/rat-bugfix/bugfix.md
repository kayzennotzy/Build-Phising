# Bugfix Requirements Document

## Introduction

This bugfix addresses 10 critical and major bugs in the RAT Android client-server connection and Firebase integration. The bugs span WebSocket connection management, Firebase initialization, command delivery, status reporting paths, and acknowledgment mechanisms. The fix ensures persistent WebSocket connections, proper Firebase fallback/retry logic, command acknowledgment system, and consistent status reporting paths.

## Bug Analysis

### Current Behavior (Defect)

1.1 WHEN WebSocket connection is needed THEN the system only connects on-demand via `ensureConnected()` and does NOT automatically connect on app startup

1.2 WHEN Firebase config fetch fails THEN the system fails silently with no fallback mechanism or retry logic

1.3 WHEN client receives command via Firebase but WebSocket is not connected THEN the system cannot respond via WebSocket causing command delivery race condition

1.4 WHEN status reporting is sent THEN the client writes to `devices/$deviceId/s` but server reads from root `devices` node causing path mismatch

1.5 WHEN WebSocket connection drops THEN the system does NOT automatically reconnect causing devices to go offline

1.6 WHEN Firebase command is received THEN the system deletes command immediately after receipt with no acknowledgment mechanism causing commands to be lost

1.7 WHEN client validates owner UID THEN the system uses embedded config while server validates against database causing owner UID mismatch

1.8 WHEN Firebase credentials are invalid THEN the system fails silently with no validation before using credentials

1.9 WHEN device connects on slow network THEN the system handshake timeout (10s) is too short causing connection failures

1.10 WHEN server sends command to client THEN the system does NOT receive acknowledgment confirming client processed the command

### Expected Behavior (Correct)

2.1 WHEN WebSocket connection is needed THEN the system SHALL establish persistent connection automatically on app startup and maintain it with auto-reconnect

2.2 WHEN Firebase config fetch fails THEN the system SHALL use fallback mechanism with retry logic and graceful degradation

2.3 WHEN client receives command via Firebase or WebSocket THEN the system SHALL ensure WebSocket is connected before attempting response and handle race conditions gracefully

2.4 WHEN status reporting is sent THEN the system SHALL write to consistent path `devices/$deviceId/s` that server can read from root `devices` node

2.5 WHEN WebSocket connection drops THEN the system SHALL automatically reconnect with exponential backoff (5s → 10s → 20s → 60s cap)

2.6 WHEN Firebase command is received THEN the system SHALL mark command as processed before deletion to ensure acknowledgment mechanism

2.7 WHEN client validates owner UID THEN the system SHALL use database-validated owner UID from server response instead of embedded config

2.8 WHEN Firebase credentials are invalid THEN the system SHALL validate credentials before initialization and log specific error messages

2.9 WHEN device connects on slow network THEN the system SHALL increase handshake timeout to 30s to accommodate slow network conditions

2.10 WHEN server sends command to client THEN the system SHALL receive and process acknowledgment confirming client processed the command

### Unchanged Behavior (Regression Prevention)

3.1 WHEN device is online and connected THEN the system SHALL CONTINUE TO process commands and send responses via WebSocket

3.2 WHEN Firebase is available and working THEN the system SHALL CONTINUE TO use Firebase for command delivery and status reporting

3.3 WHEN device sends command response THEN the system SHALL CONTINUE TO upload full response data to C2 storage

3.4 WHEN device receives WAKEUP command THEN the system SHALL CONTINUE TO trigger immediate connection and handshake

3.5 WHEN device switches between UI contexts THEN the system SHALL CONTINUE TO maintain WebSocket connection and Firebase listeners

3.6 WHEN device sends heartbeat THEN the system SHALL CONTINUE TO update both Firebase heartbeat and WebSocket ping

3.7 WHEN device handles streaming commands THEN the system SHALL CONTINUE TO establish WebSocket connection for streaming data

3.8 WHEN device processes non-streaming commands THEN the system SHALL CONTINUE TO use Firebase for command delivery

3.9 WHEN device uploads photos or files THEN the system SHALL CONTINUE TO use existing upload mechanism to C2

3.10 WHEN device handles notification data THEN the system SHALL CONTINUE TO send notifications via WebSocket
