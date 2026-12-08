# -*- coding: utf-8 -*-
"""解析 pcas-code.json -> 生成 t_region 插入 SQL 并执行灌库"""
import json
import io
import subprocess

SRC = r"D:\豆包\massage\backend\pcas-code.json"
SQL_FILE = r"D:\豆包\massage\backend\region_insert.sql"

def code6(code, level):
    """省(2位)->+0000 / 市(4位)->+00 / 区县(6位)原样"""
    c = code.strip()
    if level == 1:
        return c + "0000"
    if level == 2:
        return c + "00"
    return c

def parent_code6(code, level):
    if level == 2:
        return code + "0000"
    if level == 3:
        return code + "00"
    return ""

with io.open(SRC, encoding="utf-8") as f:
    data = json.load(f)

rows = []  # (code, name, level, parent_code)
for prov in data:
    p_code = code6(prov["code"], 1)
    rows.append((p_code, prov["name"], 1, ""))
    for city in prov.get("children", []):
        c_code = code6(city["code"], 2)
        rows.append((c_code, city["name"], 2, p_code))
        for area in city.get("children", []):
            a_code = code6(area["code"], 3)
            rows.append((a_code, area["name"], 3, c_code))

# 去重（同一 code 出现多次时保留第一条）
seen = set()
uniq = []
for r in rows:
    if r[0] in seen:
        continue
    seen.add(r[0])
    uniq.append(r)

vals = []
for i, (code, name, level, parent) in enumerate(uniq):
    name_esc = name.replace("\\", "\\\\").replace("'", "''")
    vals.append(f"('{code}','{name_esc}',{level},'{parent}',{i})")

batch_size = 500
lines = ["USE massage_ops;"]
for j in range(0, len(vals), batch_size):
    chunk = vals[j:j + batch_size]
    lines.append("INSERT INTO t_region (code,name,level,parent_code,sort) VALUES " + ",".join(chunk) + ";")
sql = "\n".join(lines)

with io.open(SQL_FILE, "w", encoding="utf-8") as f:
    f.write(sql)

print(f"rows={len(uniq)} prov={sum(1 for r in uniq if r[2]==1)} city={sum(1 for r in uniq if r[2]==2)} area={sum(1 for r in uniq if r[2]==3)}")
print("sql bytes:", len(sql.encode("utf-8")))

# 执行
cmd = [r"D:\tools\mysql-8.0.46-winx64\bin\mysql.exe",
       "--host=localhost", "-u", "root", "-p", "root",
       "--default-character-set=utf8mb4", "-e", sql]
r = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
print("mysql rc:", r.returncode)
print(r.stdout[-800:] if r.stdout else "", r.stderr[-800:] if r.stderr else "")
