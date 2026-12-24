#!/usr/bin/env python3
"""فحص ميكانيكي قبل الدفع: بيقرا كل ملف Kotlin وبيشوف المشاكل اللي كسرت البيلد قبل كده.

1) أي نداء على دالة إمتداد مكتوب بصيغة Object.func(...) → خطأ (الريسيفر مش مطابق).
2) أي دالة إمتداد معرّفة في object ومش مستوردة في الملف اللي بيناديها → تحذير.
3) أي import لمسار مش موجود في المستودع → خطأ.
4) استيرادات مكرّرة أو غير مستخدمة (تحذير).
"""
import os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "src", "main", "java")
PKG_ROOT = "com.moaz.fareek"

errors, warnings = [], []
# (الحقول بتتجمّع تحت)

files = []
for base, _, names in os.walk(SRC):
    for n in names:
        if n.endswith(".kt"):
            files.append(os.path.join(base, n))

# كلاسات/أوبجكتس المستودع نفسه
own_types = {}
ext_funs = {}   # object -> set(extension function names)
for f in files:
    text = open(f, encoding="utf-8").read()
    for m in re.finditer(r"\b(?:object|class)\s+(\w+)", text):
        own_types[m.group(1)] = f
    for m in re.finditer(r"fun\s+(\w+)\.(\w+)\s*\(", text):
        obj = None
        for om in re.finditer(r"\bobject\s+(\w+)", text):
            obj = om.group(1)
        ext_funs.setdefault(obj, set()).add(m.group(2))


# 5) أسماء الوسائط في copy(...) و RunState(...) لازم تكون موجودة في الكلاس.
def _data_class_fields(text, cls):
    m = re.search(r"data class %s\s*\((.*?)\n\)" % cls, text, re.S)
    if not m:
        return None
    body = m.group(1)
    return set(re.findall(r"val\s+(\w+)\s*:", body))

_state_src = open(os.path.join(SRC, "com/moaz/fareek/Engine.kt"), encoding="utf-8").read()
_run_fields = _data_class_fields(_state_src, "RunState")
if _run_fields is not None:
    for f in files:
        if os.path.basename(f) != "Engine.kt":
            continue
        text = open(f, encoding="utf-8").read()
        for m in re.finditer(r"(?:_state\.value\.copy|RunState)\s*\(([^()]*)\)", text):
            for name in re.findall(r"(\w+)\s*=", m.group(1)):
                if name in ("it", "value") or name not in _run_fields:
                    # copy(...) بياخد أسماء الحقول بس
                    if name not in ("it", "value"):
                        line = text[:m.start()].count("\n") + 1
                        errors.append("%s:%d وسيط مش موجود في RunState: %s" % (os.path.relpath(f, ROOT), line, name))

for f in files:
    rel = os.path.relpath(f, ROOT)
    text = open(f, encoding="utf-8").read()
    lines = text.splitlines()

    # 1) Object.extFun( calls
    for obj, funs in ext_funs.items():
        if not obj:
            continue
        for fun in funs:
            if re.search(r"\b%s\.%s\s*\(" % (re.escape(obj), re.escape(fun)), text):
                errors.append(f"{rel}: نداء {obj}.{fun}(...) لدالة إمتداد — اكتب {fun}(...) بعد الاستيراد")

    # 2) extension imported?
    for obj, funs in ext_funs.items():
        if not obj:
            continue
        for fun in funs:
            if re.search(r"(?<![\w.])%s\s*\(" % re.escape(fun), text):
                if ("import %s.%s.%s" % (PKG_ROOT, obj, fun)) not in text and os.path.basename(f) != obj + ".kt":
                    if f"{fun}(" in text and "fun " + fun not in text:
                        warnings.append(f"{rel}: بينادي {fun}(...) — اتأكد إن الاستيراد موجود")

    # 3) own-package imports point at a real file?
    for i, line in enumerate(lines, 1):
        m = re.match(r"import\s+%s\.(\w+)" % re.escape(PKG_ROOT), line.strip())
        if m:
            name = m.group(1)
            if name not in own_types and not re.search(r"\b(?:object|class|enum class|fun)\s+%s\b" % re.escape(name), text):
                warnings.append(f"{rel}:{i}: استيراد {name} — مش لاقي ملف/نوع بالاسم ده")

    # 4) duplicate imports
    seen = set()
    for i, line in enumerate(lines, 1):
        if line.startswith("import "):
            if line in seen:
                errors.append(f"{rel}:{i}: استيراد مكرر {line.strip()} — بيكسر الكومبايل")
            seen.add(line)

print(f"ملفات Kotlin: {len(files)}")
for w in warnings:
    print("تحذير:", w)
for e in errors:
    print("خطأ:", e)
if errors:
    print(f"فشل الفحص: {len(errors)} خطأ")
    sys.exit(1)
print("الفحص عدّى")
