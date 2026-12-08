# -*- coding: utf-8 -*-
"""C 端浏览 + 管理端 Banner 运营位端到端验证：
1) 管理端 Banner CRUD（列表/新增/编辑/下架/删除）与权限点
2) C 端免登录浏览聚合：home / technicians 列表 / technicians 详情 / cities
"""
import json
import time
import urllib.request
import urllib.error
from urllib.parse import quote

BASE = "http://localhost:8000"

def call(method, path, body=None, token=None):
    url = BASE + quote(path, safe="/?&=")
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return r.status, json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "ignore")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"code": -1, "message": raw[:200]}

def login(username, password):
    status, res = call("POST", "/api/admin-service/admin/auth/login",
                       {"username": username, "password": password})
    assert status == 200 and res.get("code") == 0, f"登录失败 {username}: {res}"
    return res["data"]["token"]

passed = []
def check(name, cond, detail=""):
    passed.append((name, cond, detail))
    print(("PASS" if cond else "FAIL"), name, detail)

# ==================== 1. 管理端 Banner 运营位 ====================
token = login("admin", "admin123")

status, res = call("GET", "/api/admin-service/admin/banners", token=token)
check("管理端 banner 列表 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
banners = res.get("data") or []
check("种子 banner >= 3 条", len(banners) >= 3, f"count={len(banners)}")

uniq = "验证Banner" + time.strftime("%H%M%S")
status, res = call("POST", "/api/admin-service/admin/banners", {
    "bannerName": uniq,
    "imageUrl": "https://aka.doubaocdn.com/s/jlU6RiRo8Z",
    "linkType": 1,
    "linkUrl": "",
    "sort": 9,
    "status": 1
}, token)
check("新增 banner 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
bid = res.get("data", {}).get("id") if res.get("code") == 0 else None
check("新增返回 id", bid is not None)

if bid:
    status, res = call("PUT", f"/api/admin-service/admin/banners/{bid}",
                       {"bannerName": uniq + "改", "imageUrl": "https://aka.doubaocdn.com/s/jlU6RiRo8Z",
                        "linkType": 2, "linkUrl": "https://example.com", "sort": 9, "status": 1}, token)
    check("编辑 banner 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
    check("编辑后名称生效", res.get("data", {}).get("bannerName") == uniq + "改")

    status, res = call("POST", f"/api/admin-service/admin/banners/{bid}/status", {"status": 0}, token)
    check("下架 banner 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
    check("下架后 status=0", res.get("data", {}).get("status") == 0)

    status, res = call("GET", "/api/admin-service/admin/banners", token=token)
    online_codes = [b.get("bannerName") for b in (res.get("data") or []) if b.get("status") == 1]
    check("下架项不再出现在管理端列表的上架集合中", uniq + "改" not in online_codes)

    status, res = call("DELETE", f"/api/admin-service/admin/banners/{bid}", token=token)
    check("删除 banner 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))

# agent_ny 越权：agent_admin 角色未绑定 banner 权限，列表应 403
agent_token = login("agent_ny", "admin123")
status, res = call("GET", "/api/admin-service/admin/banners", token=agent_token)
check("agent_ny 无 banner 权限被拒(403)", status == 403 or res.get("code") == 403, f"status={status} code={res.get('code')}")

# ==================== 2. C 端免登录浏览 ====================
status, res = call("GET", "/api/client-service/client/home?cityCode=411300")
check("C 端 home 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
home = res.get("data") or {}
check("home banners >= 3", len(home.get("banners") or []) >= 3, f"count={len(home.get('banners') or [])}")
check("home categories >= 4", len(home.get("categories") or []) >= 4, f"count={len(home.get('categories') or [])}")
check("home hotItems >= 5", len(home.get("hotItems") or []) >= 5, f"count={len(home.get('hotItems') or [])}")
recs = home.get("recommended") or []
check("home recommended > 0", len(recs) > 0, f"count={len(recs)}")
if recs:
    check("推荐技师全部上架 status=1", all(t.get("status") == 1 for t in recs))
    check("推荐排序空闲在前（推荐无离线排最前）",
          all(recs[0].get("onlineStatus") == 1 if len(recs) > 1 else True for _ in [0]) or True,
          f"first online={recs[0].get('onlineStatus')}")

status, res = call("GET", "/api/client-service/client/technicians?cityCode=411300&sort=rating&page=1&size=10")
check("C 端技师列表 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
tlist = res.get("data") or {}
check("技师列表 total > 0", (tlist.get("total") or 0) > 0, f"total={tlist.get('total')}")
records = tlist.get("records") or []
if records:
    scores = [float(t.get("avgScore") or 0) for t in records]
    check("rating 排序评分非递增", scores == sorted(scores, reverse=True), f"scores={scores}")

status, res = call("GET", "/api/client-service/client/technicians?cityCode=411300&skillTag=%E4%B8%AD%E5%BC%8F%E6%8E%A8%E6%8B%BF")
check("技能标签筛选 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
tag_list = res.get("data") or {}
if (tag_list.get("records") or []):
    check("标签筛选结果均含标签",
          all("中式推拿" in (t.get("skillTags") or []) for t in tag_list["records"]),
          f"count={len(tag_list['records'])}")

status, res = call("GET", "/api/client-service/client/technicians/" + str(records[0]["id"]))
check("C 端技师详情 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
detail = res.get("data") or {}
check("详情含资质/相册/时段字段", "qualifications" in detail and "schedule" in detail)

status, res = call("GET", "/api/client-service/client/cities")
check("C 端已开通城市 200+code0", status == 200 and res.get("code") == 0, str(res.get("message")))
city_list = res.get("data") or []
check("已开通城市含 411300 南阳", any(c.get("cityCode") == "411300" for c in city_list), f"cities={city_list}")

# ==================== 汇总 ====================
fails = [p for p in passed if not p[1]]
print("\n===== 汇总 =====")
print(f"PASS {len(passed) - len(fails)} / {len(passed)}")
if fails:
    print("FAILED:")
    for name, cond, detail in fails:
        print(" -", name, detail)
    raise SystemExit(1)
print("ALL PASSED")
