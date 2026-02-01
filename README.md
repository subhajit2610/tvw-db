# TVW (The Volatile Workshop) — In-Memory Key–Value Database (Java + WAL + Snapshot)

TVW (The Volatile Workshop) is a lightweight **in-memory key–value database** built in **Java + Spring Boot**.  
It supports **TTL expiration**, **LRU eviction**, **Write-Ahead Logging (WAL)**, **Snapshot persistence**, and **fast recovery on restart**.

This project was built step-by-step as an industrial hands-on backend + systems engineering project.

---

## 🚀 Features

✅ **Key–Value Operations**
- `SET key value`
- `GET key`
- `DEL key`

✅ **TTL Expiration**
- `SET key value EX ttlSeconds`
- Expired keys automatically return `null`
- Background TTL cleanup thread

✅ **Durability**
- **WAL (Write-Ahead Log)** persistence in `tvw-data/wal.log`
- **Snapshot** persistence in `tvw-snapshot/snapshot.db`
- Recovery sequence on boot:
  1) Load snapshot
  2) Replay WAL from snapshot offset
  3) Start TTL reaper

✅ **Auto Snapshot + WAL Rotation**
- Automatic snapshot every **30 seconds**
- WAL is truncated only after a successful snapshot

✅ **Observability Commands**
- `PING`
- `DBSIZE`
- `KEYS` + pattern support
- `SCAN` (cursor based)
- `INFO`
- `STATS`
- `HELP`

✅ **Memory Control**
- Max memory limit enforced (example: 64MB)
- LRU eviction using LinkedHashMap access-order

---

## 🧠 Architecture Overview

**Request Flow**
