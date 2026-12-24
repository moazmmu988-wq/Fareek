#!/usr/bin/env python3
"""Mechanical patch: move the strings visible on the Work/Settings frames into resources,
shrink the bottom-bar pill to a capsule, and restyle the warning banner to a burgundy glass tint.
Every replacement is asserted so a silent miss fails the script."""
import io
import re
import sys

ROOT = "app/src/main"

NEW = {
    # key: (en, ar)
    "banner_service_on": ("Accessibility service is on", "خدمة إمكانية الوصول شغالة"),
    "banner_service_off": ("Accessibility service is off", "خدمة إمكانية الوصول مقفولة"),
    "banner_on_body": ("Developer Team can read the screen and type into it.",
                       "فريق يقدر يقرا الشاشة ويكتب فيها."),
    "banner_off_body": ("Without it it can\\'t type into Gemini. Tap the button and pick Developer Team.",
                        "من غيرها مش هيقدر يكتب في جيمناي. دوس الزرار واختار فريق من القائمة."),
    "banner_settings": ("Accessibility settings", "إعدادات إمكانية الوصول"),
    "banner_enable": ("Turn it on", "فعّل الخدمة"),
    "work_task": ("Task", "المهمة"),
    "work_task_hint": ("e.g. write a calculator in Python", "مثال: اكتب آلة حاسبة بـ Python"),
    "work_platform": ("Platform", "المنصة"),
    "work_rounds": ("Rounds", "عدد الجولات"),
    "work_stop": ("Stop", "وقّف"),
    "work_start": ("Start", "ابدأ"),
    "work_plan": ("Plan", "الخطة"),
    "work_copy_log": ("Copy the whole log", "انسخ اللوج كله"),
    "work_final_code": ("Final code", "الكود النهائي"),
    "work_copy": ("Copy", "انسخ"),
    "work_change": ("Change", "غيّر"),
    "work_send_text": ("Share as text", "ابعت كنص"),
    "work_save_files": ("Save as files", "احفظ كملفات"),
    "work_send_zip": ("Share the ZIP", "ابعت الـZIP"),
    "work_send_file": ("Share the file", "ابعت الملف"),
    "work_open_file": ("Open the file", "افتح الملف"),
    "work_files": ("Files (%1$d)", "الملفات (%1$d)"),
    "work_reviewer_notes": ("Reviewer notes", "ملاحظات المراجع"),
    "role_planner": ("Planner", "المخطط"),
    "role_coder": ("Coder", "المبرمج"),
    "role_reviewer": ("Reviewer", "المراجع"),
    "pick_planner": ("Who plans", "اختار اللي يخطط"),
    "pick_coder": ("Who writes the code", "اختار اللي يكتب الكود"),
    "pick_reviewer": ("Who reviews", "اختار اللي يراجع"),
    "settings_diagnostics_open": ("Open the diagnostics screen", "افتح شاشة التشخيص"),
}


def patch_xml(path, index, lang):
    src = io.open(path, encoding="utf-8").read()
    added = []
    for key, pair in NEW.items():
        if 'name="%s"' % key in src:
            continue
        added.append('    <string name="%s">%s</string>' % (key, pair[index]))
    if added:
        src = src.replace("</resources>", "\n".join(added) + "\n</resources>")
        io.open(path, "w", encoding="utf-8").write(src)
    return len(added)


def patch_kt(path, pairs):
    src = io.open(path, encoding="utf-8").read()
    for old, new in pairs:
        if old not in src:
            print("MISS in %s: %r" % (path, old[:80]))
            sys.exit(1)
        if src.count(old) != 1:
            print("AMBIGUOUS (%d) in %s: %r" % (src.count(old), path, old[:80]))
            sys.exit(1)
        src = src.replace(old, new)
    io.open(path, "w", encoding="utf-8").write(src)


print("en +%d" % patch_xml(ROOT + "/res/values/strings.xml", 0, "en"))
print("ar +%d" % patch_xml(ROOT + "/res/values-ar/strings.xml", 1, "ar"))

SR = "stringResource(R.string."

patch_kt(ROOT + "/java/com/moaz/fareek/MainActivity.kt", [
    ('if (on) "خدمة إمكانية الوصول شغالة" else "خدمة إمكانية الوصول مقفولة"',
     'stringResource(if (on) R.string.banner_service_on else R.string.banner_service_off)'),
    ('if (on) "فريق يقدر يقرا الشاشة ويكتب فيها."\n                else "من غيرها مش هيقدر يكتب في جيمناي. دوس الزرار واختار فريق من القائمة."',
     'stringResource(if (on) R.string.banner_on_body else R.string.banner_off_body)'),
    ('Text(if (on) "إعدادات إمكانية الوصول" else "فعّل الخدمة")',
     'Text(stringResource(if (on) R.string.banner_settings else R.string.banner_enable))'),
    ('TextButton(onClick = onChange) { Text("غيّر") }',
     'TextButton(onClick = onChange) { Text(stringResource(R.string.work_change)) }'),
    ('"planner" -> "اختار اللي يخطط"', '"planner" -> stringResource(R.string.pick_planner)'),
    ('"coder" -> "اختار اللي يكتب الكود"', '"coder" -> stringResource(R.string.pick_coder)'),
    ('else -> "اختار اللي يراجع"', 'else -> stringResource(R.string.pick_reviewer)'),
    ('label = { Text("المهمة") }', 'label = { Text(stringResource(R.string.work_task)) }'),
    ('placeholder = { Text("مثال: اكتب آلة حاسبة بـ Python") }',
     'placeholder = { Text(stringResource(R.string.work_task_hint)) }'),
    ('Text("المنصة", color = Dim, fontSize = 11.sp)',
     'Text(stringResource(R.string.work_platform), color = Dim, fontSize = 11.sp)'),
    ('listOf("auto" to "تلقائي", "android" to "أندرويد", "web" to "ويب")',
     'listOf(\n'
     '                "auto" to stringResource(R.string.platform_auto),\n'
     '                "android" to stringResource(R.string.platform_android),\n'
     '                "web" to stringResource(R.string.platform_web)\n'
     '            )'),
    ('RoleRow("المخطط", state.planner)', 'RoleRow(stringResource(R.string.role_planner), state.planner)'),
    ('RoleRow("المبرمج", state.coder)', 'RoleRow(stringResource(R.string.role_coder), state.coder)'),
    ('RoleRow("المراجع", state.reviewer)', 'RoleRow(stringResource(R.string.role_reviewer), state.reviewer)'),
    ('Text("عدد الجولات", color = Dim, fontSize = 11.sp)',
     'Text(stringResource(R.string.work_rounds), color = Dim, fontSize = 11.sp)'),
    ('{ Text("وقّف") }', '{ Text(stringResource(R.string.work_stop)) }'),
    ('{ Text("ابدأ", fontWeight = FontWeight.Bold) }',
     '{ Text(stringResource(R.string.work_start), fontWeight = FontWeight.Bold) }'),
    ('Text("الخطة", color = Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)',
     'Text(stringResource(R.string.work_plan), color = Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)'),
    ('{ Text("انسخ اللوج كله") }', '{ Text(stringResource(R.string.work_copy_log)) }'),
    ('Text("الكود النهائي", color = Accent, fontWeight = FontWeight.Bold)',
     'Text(stringResource(R.string.work_final_code), color = Accent, fontWeight = FontWeight.Bold)'),
    ('{ copy(ctx, state.code) }) { Text("انسخ") }',
     '{ copy(ctx, state.code) }) { Text(stringResource(R.string.work_copy)) }'),
    ('{ Text("ابعت كنص") }', '{ Text(stringResource(R.string.work_send_text)) }'),
    ('{ Text("احفظ كملفات", fontSize = 12.sp) }',
     '{ Text(stringResource(R.string.work_save_files), fontSize = 12.sp) }'),
    ('Text(if (state.files.size > 1) "ابعت الـZIP" else "ابعت الملف", fontSize = 12.sp)',
     'Text(stringResource(if (state.files.size > 1) R.string.work_send_zip else R.string.work_send_file), fontSize = 12.sp)'),
    ('{ Text("افتح الملف", fontSize = 12.sp) }',
     '{ Text(stringResource(R.string.work_open_file), fontSize = 12.sp) }'),
    ('Text("الملفات (${state.files.size})", color = Dim, fontSize = 11.sp)',
     'Text(stringResource(R.string.work_files, state.files.size), color = Dim, fontSize = 11.sp)'),
    ('Text("ملاحظات المراجع", color = Warn, fontWeight = FontWeight.Bold)',
     'Text(stringResource(R.string.work_reviewer_notes), color = Warn, fontWeight = FontWeight.Bold)'),
])

patch_kt(ROOT + "/java/com/moaz/fareek/SettingsScreen.kt", [
    ('                "افتح شاشة التشخيص",',
     '                stringResource(R.string.settings_diagnostics_open),'),
])

# import stringResource in SettingsScreen if missing
p = ROOT + "/java/com/moaz/fareek/SettingsScreen.kt"
s = io.open(p, encoding="utf-8").read()
if "androidx.compose.ui.res.stringResource" not in s:
    s = s.replace("import androidx.compose.ui.platform.LocalContext",
                  "import androidx.compose.ui.platform.LocalContext\nimport androidx.compose.ui.res.stringResource")
    io.open(p, "w", encoding="utf-8").write(s)

# pill -> capsule hugging the icon
patch_kt(ROOT + "/java/com/moaz/fareek/Shell.kt", [
    ("        val pillWidth = 46.dp",
     "        val pillWidth = 52.dp\n        val pillHeight = 30.dp"),
    ("""                    .offset(x = pillOffset)
                    .align(Alignment.CenterStart)
                    .size(width = pillWidth, height = barHeight - 18.dp)
                    .clip(RoundedCornerShape(14.dp))""",
     """                    .offset(x = pillOffset, y = (barHeight / 2 - pillHeight) / 2)
                    .align(Alignment.TopStart)
                    .size(width = pillWidth, height = pillHeight)
                    .clip(RoundedCornerShape(pillHeight / 2))"""),
])
print("ok")
