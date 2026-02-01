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
Browser / Terminal

↓

StoreController (HTTP endpoint)

↓

VolatileStoreService (boot orchestration + WAL + Snapshot)

↓

TVWengine (in-memory core command execution)

↓


Persistence layer:
AOFLogger (WAL)

SnapshotManager (Snapshot)


### ✅ Why separate layers?
- **TVWengine** = in-memory storage + command execution
- **VolatileStoreService** = persistence orchestration (WAL / Snapshot / Recovery)
- **AOFLogger** = file append + replay
- **SnapshotManager** = snapshot save/load

This keeps the code clean and scalable.

---

## 📂 Persistence Files

TVW stores data in these local folders:

- **WAL file**
tvw-data/wal.log
- **Snapshot file**
tvw-data/wal.log
- **Snapshot file**

Snapshot format:
#WAL_OFFSET=<number>
key=value=expireAt

---

## 🧾 Supported Commands

All commands can be executed using:
/store/cmd?q=<COMMAND>


### ✅ Core Commands
| Command | Example | Output |
|--------|---------|--------|
| PING | `PING` | `PONG` |
| SET | `SET a 111` | `OK` |
| SET with TTL | `SET tkey 999 EX 3` | `OK` |
| GET | `GET a` | `111` / `null` |
| DEL | `DEL a` | `1` or `0` |

### ✅ Persistence Commands
| Command | Example | Output |
|--------|---------|--------|
| SNAP | `SNAP` | `SNAPSHOT_SAVED` |

### ✅ Observability Commands
| Command | Example | Output |
|--------|---------|--------|
| DBSIZE | `DBSIZE` | `3` |
| KEYS | `KEYS` | `a b x` |
| KEYS pattern | `KEYS user:*` | `user:1 user:2` |
| SCAN | `SCAN 0` | `cursor=<n> keys=<list>` |
| SCAN MATCH | `SCAN 0 MATCH user:*` | filtered keys |
| STATS | `STATS` | sets/gets/dels counters |
| INFO | `INFO` | engine + wal + snapshot stats |
| HELP | `HELP` | list of commands |

---

## 🌐 API Usage Examples (Browser)

Just type these in your browser:

### ✅ Core Commands
| Command | Example | Output |
|--------|---------|--------|
| PING | `PING` | `PONG` |
| SET | `SET a 111` | `OK` |
| SET with TTL | `SET tkey 999 EX 3` | `OK` |
| GET | `GET a` | `111` / `null` |
| DEL | `DEL a` | `1` or `0` |

### ✅ Persistence Commands
| Command | Example | Output |
|--------|---------|--------|
| SNAP | `SNAP` | `SNAPSHOT_SAVED` |

### ✅ Observability Commands
| Command | Example | Output |
|--------|---------|--------|
| DBSIZE | `DBSIZE` | `3` |
| KEYS | `KEYS` | `a b x` |
| KEYS pattern | `KEYS user:*` | `user:1 user:2` |
| SCAN | `SCAN 0` | `cursor=<n> keys=<list>` |
| SCAN MATCH | `SCAN 0 MATCH user:*` | filtered keys |
| STATS | `STATS` | sets/gets/dels counters |
| INFO | `INFO` | engine + wal + snapshot stats |
| HELP | `HELP` | list of commands |

---

## 🌐 API Usage Examples (Browser)

Just type these in your browser:

http://localhost:8080/store/cmd?q=PING

http://localhost:8080/store/cmd?q=SET%20a%20111

http://localhost:8080/store/cmd?q=GET%20a

http://localhost:8080/store/cmd?q=SET%20tkey%20999%20EX%203

http://localhost:8080/store/cmd?q=DEL%20a

http://localhost:8080/store/cmd?q=DBSIZE

http://localhost:8080/store/cmd?q=KEYS

http://localhost:8080/store/cmd?q=KEYS%20user

http://localhost:8080/store/cmd?q=SCAN%200

http://localhost:8080/store/cmd?q=SCAN%200%20MATCH%20user

http://localhost:8080/store/cmd?q=INFO

http://localhost:8080/store/cmd?q=STATS

http://localhost:8080/store/cmd?q=SNAP


---

### 🖥️ API Usage Examples (Terminal PowerShell)

## ✅ SET + GET
```powershell
curl.exe "http://localhost:8080/store/cmd?q=SET%20a%20111"
curl.exe "http://localhost:8080/store/cmd?q=GET%20a"

---

## 🖥️ API Usage Examples (Terminal PowerShell)

### ✅ SET + GET
```powershell
curl.exe "http://localhost:8080/store/cmd?q=SET%20a%20111"
curl.exe "http://localhost:8080/store/cmd?q=GET%20a"

✅ TTL test
curl.exe "http://localhost:8080/store/cmd?q=SET%20tkey%20999%20EX%203"
curl.exe "http://localhost:8080/store/cmd?q=GET%20tkey"
timeout /t 4
curl.exe "http://localhost:8080/store/cmd?q=GET%20tkey"

✅ Snapshot save
curl.exe "http://localhost:8080/store/cmd?q=SNAP"
type tvw-snapshot\snapshot.db
type tvw-data\wal.log

---

### 🧩 Future Improvements (Next Version Ideas)

Authentication / multi-user store

Namespace support

Better parser (quoted strings, JSON values)

Background compaction

EXPIRE key seconds

INCR key

FLUSHALL

Metrics endpoint /metrics

👨‍💻 Author

Subhajit Roy
