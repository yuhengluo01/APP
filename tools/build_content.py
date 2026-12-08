#!/usr/bin/env python3
"""
把 content/*.txt 题库（方便手写的格式）转成 app/src/main/assets/*.json。

格式：
@region id | 名称 | emoji | 背景色 | 强调色
# 章节名
## 关卡名 | 怪物(slime/golem/bat/ghost/dragon) [| boss]
C 卡片标题 | 卡片内容（\\n 换行）
Q 题干 | 正确答案 | 错误1 | 错误2 | 错误3 | 解析
O 题干 | 第一步 >> 第二步 >> 第三步 | 解析
M 题干 | 左1 == 右1 ;; 左2 == 右2 ;; ... | 解析
以 // 开头的行是注释。
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "content"
OUT = ROOT / "app" / "src" / "main" / "assets"
PREFIX = {"english": "en", "math": "ma", "politics": "po"}


def fail(path, n, msg):
    sys.exit(f"{path.name}:{n}: {msg}")


def split(s):
    return [x.strip() for x in s.split(" | ")]


def convert(path):
    region = None
    ch = None
    lv = None
    for n, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith("//"):
            continue
        if line.startswith("@region "):
            rid, name, emoji, bg, accent = split(line[8:])
            region = {"id": rid, "name": name, "emoji": emoji, "bg": bg, "accent": accent, "chapters": []}
        elif line.startswith("## "):
            parts = split(line[3:])
            ch_no = len(region["chapters"])
            lv_no = len(ch["levels"]) + 1
            lv = {
                "id": f"{PREFIX[region['id']]}-{ch_no}-{lv_no}",
                "name": parts[0],
                "monster": parts[1] if len(parts) > 1 else "slime",
                "boss": len(parts) > 2 and parts[2] == "boss",
                "cards": [],
                "qs": [],
            }
            ch["levels"].append(lv)
        elif line.startswith("# "):
            ch = {"name": line[2:].strip(), "levels": []}
            region["chapters"].append(ch)
        elif line[:2] == "C ":
            p = split(line[2:])
            if len(p) != 2:
                fail(path, n, "卡片要 2 段")
            lv["cards"].append([p[0], p[1].replace("\\n", "\n")])
        elif line[:2] == "Q ":
            p = split(line[2:])
            if len(p) < 4:
                fail(path, n, f"选择题至少要 题干+2个选项+解析，现在 {len(p)} 段")
            opts = p[1:-1]
            if len(set(opts)) != len(opts):
                fail(path, n, "选项重复")
            lv["qs"].append({"t": "c", "q": p[0], "o": opts, "e": p[-1]})
        elif line[:2] == "O ":
            p = split(line[2:])
            if len(p) != 3:
                fail(path, n, "排序题要 3 段")
            items = [x.strip() for x in p[1].split(" >> ")]
            if len(items) < 3 or len(set(items)) != len(items):
                fail(path, n, "排序项至少 3 个且不能重复")
            lv["qs"].append({"t": "o", "q": p[0], "i": items, "e": p[2]})
        elif line[:2] == "M ":
            p = split(line[2:])
            if len(p) != 3:
                fail(path, n, "配对题要 3 段")
            pairs = [[y.strip() for y in x.split(" == ")] for x in p[1].split(" ;; ")]
            if any(len(x) != 2 for x in pairs) or len(pairs) < 3:
                fail(path, n, "配对格式不对")
            if len({x[1] for x in pairs}) != len(pairs) or len({x[0] for x in pairs}) != len(pairs):
                fail(path, n, "配对两边都不能重复")
            lv["qs"].append({"t": "m", "q": p[0], "p": pairs, "e": p[2]})
        else:
            fail(path, n, "看不懂这一行: " + line[:30])
    return region


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    total = 0
    for path in sorted(SRC.glob("*.txt")):
        region = convert(path)
        levels = [l for c in region["chapters"] for l in c["levels"]]
        qs = sum(len(l["qs"]) for l in levels)
        total += qs
        for l in levels:
            if not l["qs"]:
                sys.exit(f"{path.name}: 关卡 {l['name']} 没有题")
        print(f"{region['name']}: {len(region['chapters'])} 章 {len(levels)} 关 {qs} 题 "
              f"{sum(len(l['cards']) for l in levels)} 张卡")
        (OUT / f"{region['id']}.json").write_text(
            json.dumps(region, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print("总题数", total)


if __name__ == "__main__":
    main()
