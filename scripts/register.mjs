import fs from "node:fs";
import crypto from "node:crypto";

const FILE = "docs/profiles.json";
const title = (process.env.TITLE || "").trim();
const body = process.env.BODY || "";

let nick = title.replace(/^\[profile\]\s*/i, "").trim();
if (!nick) nick = ((body.match(/\*\*nick:\*\*\s*(\S+)/i) || [])[1] || "").trim();
nick = nick.replace(/[^A-Za-z0-9_]/g, "");
if (nick.length < 3 || nick.length > 16) { console.log("bad nick, skip"); process.exit(0); }

const h = crypto.createHash("md5").update("OfflinePlayer:" + nick).digest();
h[6] = (h[6] & 0x0f) | 0x30;
h[8] = (h[8] & 0x3f) | 0x80;
const hex = h.toString("hex");
const uuid = [hex.slice(0,8),hex.slice(8,12),hex.slice(12,16),hex.slice(16,20),hex.slice(20)].join("-");
const about = ((body.match(/\*\*about:\*\*\s*(.+)/i) || [])[1] || "").trim().slice(0, 80);

let db = { updated: "", profiles: [] };
try { db = JSON.parse(fs.readFileSync(FILE, "utf8")); } catch {}
if (!Array.isArray(db.profiles)) db.profiles = [];
if (!db.profiles.some(p => p.name.toLowerCase() === nick.toLowerCase()))
  db.profiles.push({ name: nick, uuid, about, created: new Date().toISOString().slice(0,10) });
db.profiles.sort((a, b) => a.name.toLowerCase().localeCompare(b.name.toLowerCase()));
db.updated = new Date().toISOString().slice(0,19).replace("T"," ") + " UTC";

fs.writeFileSync(FILE, JSON.stringify(db, null, 2) + "\n");
console.log("registered", nick, uuid);
