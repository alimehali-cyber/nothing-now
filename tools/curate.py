# -*- coding: utf-8 -*-
"""Merges the hand-written training content with the upstream 3D clips.

The 3D clips, rigs, skins and equipment files come from the MIT-licensed
"talktofit-3d-exercises" project (see THIRD_PARTY_NOTICES.md). This script only
copies the files the app actually shows, writes the app's `exercises.json`
(Persian + English coaching content), and writes the small `catalog.json` the
vendored 3D player reads.

Usage:
    python3 tools/curate.py --source /path/to/talktofit-3d-exercises

The output is committed, so a normal build does not need the source checkout.
"""

import argparse
import json
import os
import shutil
import struct
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from exercises_lower import LOWER
from exercises_upper import UPPER
from exercises_core import CORE, CARDIO, MOBILITY
from derive import build as build_derived

MUSCLE_FA = {
    "Quads": "چهارسر ران",
    "Glutes": "سرینی",
    "Hamstrings": "همسترینگ",
    "Adductors": "کشاله",
    "Abductors": "بیرون ران",
    "Calves": "ساق پا",
    "Tibialis": "ساق جلو",
    "Chest": "سینه",
    "Front Delts": "سرشانه‌ی جلو",
    "Side Delts": "سرشانه‌ی کنار",
    "Rear Delts": "سرشانه‌ی پشت",
    "Traps": "ذوزنقه",
    "Lats": "زیربغل",
    "Upper Back": "بالای پشت",
    "Lower Back": "کمر",
    "Biceps": "جلو بازو",
    "Triceps": "پشت بازو",
    "Forearms": "ساعد",
    "Core": "شکم",
    "Obliques": "پهلو",
    "Hip Flexors": "خم‌کننده‌ی ران",
    "Neck": "گردن",
}

MISTAKE_FA = {
    "Arm does not straighten": "آرنج کامل باز نمی‌شود",
    "Arms do not straighten": "آرنج‌ها کامل باز نمی‌شوند",
    "Arms go too high": "دست‌ها بیش از حد بالا می‌روند",
    "Arms go too low": "دست‌ها بیش از حد پایین می‌روند",
    "Arms stop short": "دست‌ها تا انتها بالا نمی‌روند",
    "Back knee stays too high": "زانوی عقب بالا می‌ماند",
    "Back leaves the pad": "کمر از تکیه‌گاه جدا می‌شود",
    "Back leaves the wall": "کمر از دیوار جدا می‌شود",
    "Back moves only a little": "حرکت کمر خیلی کم است",
    "Back rounds": "کمر گرد می‌شود",
    "Bar stops too high": "میله زیادی بالا می‌ماند",
    "Body jerks up": "بدن با تکان بالا می‌آید",
    "Body leans away": "بدن به پهلو خم می‌شود",
    "Body leans forward to help": "بدن برای کمک به جلو خم می‌شود",
    "Body rocks forward": "بدن به جلو تاب می‌خورد",
    "Body swings": "بدن تاب می‌خورد",
    "Body swings to help": "بدن برای کمک تاب می‌خورد",
    "Chest falls forward": "سینه به جلو می‌افتد",
    "Chest rolls forward": "سینه به جلو می‌چرخد",
    "Chest stays far from the bar": "سینه از میله دور می‌ماند",
    "Chest stays far from the door": "سینه از چارچوب دور می‌ماند",
    "Chest swings up": "سینه بالا می‌آید",
    "Chin is pulled to the chest": "چانه به سینه چسبیده",
    "Chin reaches for the bar": "گردن برای رسیدن به میله دراز می‌شود",
    "Chin stays below the bar": "چانه از میله رد نمی‌شود",
    "Elbow drops": "آرنج پایین می‌افتد",
    "Elbows bend into a press": "آرنج‌ها خم می‌شوند و حرکت به پرس تبدیل می‌شود",
    "Elbows bend into a row": "آرنج‌ها خم می‌شوند و حرکت به قایقی تبدیل می‌شود",
    "Elbows bend too much": "آرنج‌ها بیش از حد خم می‌شوند",
    "Elbows bend, it becomes a pushdown": "آرنج خم می‌شود و به پشت بازو تبدیل می‌شود",
    "Elbows drift forward": "آرنج‌ها به جلو می‌روند",
    "Elbows drop": "آرنج‌ها پایین می‌افتند",
    "Elbows flare out": "آرنج‌ها به بیرون باز می‌شوند",
    "Elbows spread apart": "آرنج‌ها از هم باز می‌شوند",
    "Elbows stop too early": "آرنج‌ها زود متوقف می‌شوند",
    "Foot lands too far in front": "پا خیلی جلوتر از بدن فرود می‌آید",
    "Going up too far": "بالا آمدن بیش از حد",
    "Hands drop from the face": "دست‌ها از صورت پایین می‌آیند",
    "Hanging on the handles": "به دسته‌ها آویزان می‌شوی",
    "Head drops forward": "سر به جلو می‌افتد",
    "Head is thrown back": "سر به عقب پرت می‌شود",
    "Head pushes forward": "سر به جلو فشار می‌آید",
    "Heels come off the floor": "پاشنه‌ها از زمین بلند می‌شوند",
    "Heels rise only half of the way": "پاشنه‌ها نصفه بالا می‌آیند",
    "Hips are too high": "باسن زیادی بالاست",
    "Hips come off the bench": "باسن از نیمکت بلند می‌شود",
    "Hips drop": "باسن پایین می‌افتد",
    "Hips lift to help": "لگن برای کمک بالا می‌آید",
    "Hips roll back": "لگن به عقب می‌چرخد",
    "Hips roll open": "لگن باز می‌چرخد",
    "Hips sag": "باسن افت می‌کند",
    "Hips start too low": "لگن از ابتدا زیادی پایین است",
    "Hips stop too low": "لگن در پایین متوقف می‌شود",
    "Knees cave in": "زانوها به داخل می‌ریزند",
    "Knees do not straighten": "زانوها کامل صاف نمی‌شوند",
    "Knees point outwards": "زانوها به بیرون می‌چرخند",
    "Knees stay too low": "زانوها پایین می‌مانند",
    "Leaning back at the top": "در بالا به عقب تکیه می‌دهی",
    "Leaning back to pull": "برای کشیدن به عقب تکیه می‌دهی",
    "Leaning far back": "زیادی به عقب تکیه می‌دهی",
    "Leaning on the weight": "روی وزنه تکیه می‌دهی",
    "Leaning too far back": "بیش از حد به عقب تکیه می‌دهی",
    "Legs kick to help": "پاها برای کمک تاب می‌خورند",
    "Legs lift only a little": "پاها کم بالا می‌آیند",
    "Legs open only halfway": "پاها نصفه باز می‌شوند",
    "Lower back arches": "کمر قوس برمی‌دارد",
    "Lower back lifts off the floor": "کمر از زمین بلند می‌شود",
    "Not deep enough": "به اندازه‌ی کافی عمق نداری",
    "Not far enough": "دامنه‌ی حرکت کامل نیست",
    "Only half of the way": "فقط نصف مسیر",
    "Only half of the way down": "فقط نصف مسیر پایین",
    "Only the arms move": "فقط دست‌ها حرکت می‌کنند",
    "Rushing the reps": "تکرارها با شتاب انجام می‌شوند",
    "Shoulders creep up to the ears": "شانه‌ها به سمت گوش بالا می‌آیند",
    "Shoulders rise only a little": "شانه‌ها کم بالا می‌آیند",
    "Shoulders roll forward": "شانه‌ها به جلو می‌چرخند",
    "Shoulders sink to the ears": "شانه‌ها بالا و نزدیک گوش می‌شوند",
    "Sitting too high": "زیادی بالا نشسته‌ای",
    "Squat is too shallow": "اسکوات کم‌عمق است",
    "Squatting instead of hinging": "به جای باز کردن لگن، زانو را خم می‌کنی",
    "Too much up and down": "بالا و پایین رفتن زیاد است",
    "Torso tips over the front leg": "تنه روی پای جلو می‌افتد",
    "Trunk gives way to the pull": "تنه در برابر کشش می‌چرخد",
    "Upper back slouches": "بالای پشت قوز می‌کند",
    "Weight drifts forward": "وزن به جلو می‌رود",
    "Wrists bend back": "مچ‌ها به عقب خم می‌شوند",
    "Arm stops short": "دست تا انتها نمی‌رسد",
    "Arms do not lock out": "آرنج‌ها کامل باز نمی‌شوند",
    "Arms go too far back": "دست‌ها بیش از حد به عقب می‌روند",
    "Arms stop too early": "دست‌ها زود متوقف می‌شوند",
    "Back rounds in the pull": "کمر در حین کشش گرد می‌شود",
    "Back stays flat": "کمر صاف نمی‌ماند",
    "Back stays straight": "کمر راست نمی‌ماند",
    "Bending forward as well": "بدن به جلو هم خم می‌شود",
    "Body tips forward to help": "بدن برای کمک به جلو خم می‌شود",
    "Body tips to one side": "بدن به یک پهلو خم می‌شود",
    "Catching with stiff legs": "گرفتن با پای صاف",
    "Chest caves in": "سینه تو می‌رود",
    "Elbow leaves the side": "آرنج از کنار تنه جدا می‌شود",
    "Elbows go too high": "آرنج‌ها بیش از حد بالا می‌روند",
    "Eyes leave the weight": "نگاه از وزنه جدا می‌شود",
    "Feet move only half of the way": "پاها نصف راه را می‌روند",
    "Feet stay too far out": "پاها بیش از حد باز می‌مانند",
    "Forearms lift off the legs": "ساعدها از پا جدا می‌شوند",
    "Handles stop too high": "دستگیره‌ها زیادی بالا می‌مانند",
    "Hands stop too high": "دست‌ها زیادی بالا می‌مانند",
    "Hanging on the straps": "آویزان شدن به تسمه‌ها",
    "Head hangs back": "سر به عقب می‌افتد",
    "Head lifts off the mat": "سر از تشک بلند می‌شود",
    "Head lifts out of the water": "سر از آب بیرون می‌آید",
    "Head moves only a little": "سر خیلی کم حرکت می‌کند",
    "Head pokes forward": "سر به جلو می‌آید",
    "Heel comes off the floor": "پاشنه از زمین بلند می‌شود",
    "Heels sink only half of the way": "پاشنه‌ها نصف راه پایین می‌روند",
    "Hip drops to the side": "لگن به یک پهلو می‌افتد",
    "Hips bend": "لگن خم می‌شود",
    "Hips roll back with the chest": "لگن با سینه به عقب می‌چرخد",
    "Hips sit back to pull": "لگن برای کشیدن عقب می‌نشیند",
    "Hips turn with the row": "لگن با حرکت قایقی می‌چرخد",
    "Knee bends only a little": "زانو خیلی کم خم می‌شود",
    "Knee caves in": "زانو به داخل می‌ریزد",
    "Knees bend": "زانوها خم می‌شوند",
    "Knees bend too much": "زانوها بیش از حد خم می‌شوند",
    "Knees pull up": "زانوها بالا کشیده می‌شوند",
    "Landing on stiff legs": "فرود با پای صاف",
    "Leaning back to help": "برای کمک به عقب تکیه می‌دهد",
    "Leaning over to push off": "برای شروع به جلو خم می‌شود",
    "Leg does not reach down": "پا تا پایین نمی‌رسد",
    "Leg slides only halfway": "پا فقط نصف راه سُـر می‌خورد",
    "Leg stops halfway": "پا نصف راه متوقف می‌شود",
    "Legs close only halfway": "پاها فقط نصف راه بسته می‌شوند",
    "Legs drop": "پاها می‌افتند",
    "Legs sink": "پاها فرو می‌روند",
    "Legs stay too straight": "پاها بیش از حد صاف می‌مانند",
    "Lower back arches too much": "کمر بیش از حد قوس برمی‌دارد",
    "Movement is too small": "دامنه‌ی حرکت خیلی کم است",
    "Pulling on the neck": "کشیدن گردن",
    "Ribs lift and the back arches": "دنده‌ها بالا می‌آیند و کمر قوس برمی‌دارد",
    "Shoulders lift": "شانه‌ها بالا می‌آیند",
    "Shoulders lift to help": "شانه‌ها برای کمک بالا می‌آیند",
    "Stopping too early": "زود متوقف شدن",
    "Toes lift only half of the way": "پنجه‌ها نصف راه بالا می‌روند",
    "Trunk twists": "تنه می‌چرخد",
}

ALL = LOWER + UPPER + CORE + CARDIO + MOBILITY


def clip_header(path):
    with open(path, "rb") as f:
        head = f.read(65536)
    if head[:4] != b"TTF1":
        raise ValueError("not a TTF1 clip: " + path)
    start = struct.unpack("<I", head[4:8])[0]
    return json.loads(head[8:start].decode("utf-8").strip())


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", required=True, help="checkout of talktofit-3d-exercises")
    parser.add_argument("--app", default=os.path.join(os.path.dirname(__file__), "..", "app"))
    parser.add_argument("--all", action="store_true",
                        help="include every clip in the upstream library, not only the hand-written 97")
    args = parser.parse_args()

    source = os.path.abspath(args.source)
    assets = os.path.abspath(os.path.join(args.app, "src", "main", "assets"))
    data_out = os.path.join(assets, "data")

    with open(os.path.join(source, "data", "catalog.json"), encoding="utf-8") as f:
        catalog = {e["id"]: e for e in json.load(f)}

    entries = list(ALL)
    if args.all:
        entries += build_derived(catalog, {e["id"] for e in ALL})

    ids = [e["id"] for e in entries]
    if len(ids) != len(set(ids)):
        raise SystemExit("duplicate exercise ids in the content files")
    unknown = [i for i in ids if i not in catalog]
    if unknown:
        raise SystemExit("not in the upstream catalog: %s" % unknown)
    if args.all and len(entries) != len(catalog):
        raise SystemExit("upstream has %d clips but only %d entries were built"
                         % (len(catalog), len(entries)))

    clips_out = os.path.join(data_out, "clips")
    rigs_out = os.path.join(data_out, "rigs")
    equipment_out = os.path.join(data_out, "equipment")
    skins_out = os.path.join(data_out, "skins")
    for folder in (clips_out, rigs_out, equipment_out, skins_out):
        os.makedirs(folder, exist_ok=True)

    rigs, equipment = set(), set()
    player_catalog, exercises = [], []

    for entry in entries:
        item = catalog[entry["id"]]
        for label in {m["label"] for m in item["mistakes"]}:
            if label not in MISTAKE_FA:
                raise SystemExit("add a Persian label for: %s" % label)

        for sex in ("male", "female"):
            name = "%s-%s.bin" % (entry["id"], sex)
            src = os.path.join(source, "data", "clips", name)
            shutil.copyfile(src, os.path.join(clips_out, name))
            header = clip_header(src)
            rigs.add(header["rig"])
            if header.get("stationary"):
                equipment.add(header["stationary"])
            if header.get("prop"):
                equipment.add(header["prop"])
            equipment.update(piece[0] for piece in header.get("pieces", []))
            equipment.update(header.get("rigid", []))

        exercises.append({
            "id": entry["id"],
            "name": {"fa": entry["fa"], "en": item["name"]},
            "pattern": entry["pattern"],
            "level": entry["level"],
            "kind": entry["kind"],
            "equipment": entry["equipment"],
            "compound": entry.get("compound", False),
            "unilateral": entry.get("unilateral", False),
            "isometric": entry.get("isometric", False),
            "tempo": {"fa": entry["tempo"][0], "en": entry["tempo"][1]},
            "cues": {"fa": entry["cues"][0], "en": entry["cues"][1]},
            "safety": entry.get("safety", []),
            "next": entry.get("next"),
            "frames": item["frames"],
            "fps": item["fps"],
            "muscles": item["muscles"],
            "mistakes": [
                {
                    "id": mistake["id"],
                    "region": mistake["region"],
                    "label": {"fa": MISTAKE_FA[mistake["label"]], "en": mistake["label"]},
                }
                for mistake in item["mistakes"]
            ],
        })

        player_catalog.append({
            "id": item["id"], "name": item["name"], "muscles": item["muscles"],
            "mistakes": item["mistakes"], "frames": item["frames"], "fps": item["fps"],
            "set": item.get("set", ""),
        })

    for rig in sorted(rigs):
        for extension in (".json", ".bin"):
            shutil.copyfile(os.path.join(source, "data", "rigs", rig + extension),
                            os.path.join(rigs_out, rig + extension))

    for name in sorted(equipment):
        for extension in (".json", ".bin"):
            shutil.copyfile(os.path.join(source, "data", "equipment", name + extension),
                            os.path.join(equipment_out, name + extension))

    for sex in ("male", "female"):
        shutil.copyfile(os.path.join(source, "data", "skins", sex + ".jpg"),
                        os.path.join(skins_out, sex + ".jpg"))

    with open(os.path.join(data_out, "catalog.json"), "w", encoding="utf-8") as f:
        json.dump(player_catalog, f, ensure_ascii=False, separators=(",", ":"))

    library = {
        "version": 1,
        "source": "talktofit-3d-exercises (MIT), see THIRD_PARTY_NOTICES.md",
        "muscles": MUSCLE_FA,
        "exercises": exercises,
    }
    with open(os.path.join(assets, "exercises.json"), "w", encoding="utf-8") as f:
        json.dump(library, f, ensure_ascii=False, indent=1)

    print("exercises: %d" % len(exercises))
    print("rigs: %d, equipment: %d" % (len(rigs), len(equipment)))
    total = 0
    for root, _, files in os.walk(data_out):
        total += sum(os.path.getsize(os.path.join(root, name)) for name in files)
    print("asset size: %.1f MB" % (total / 1e6))


if __name__ == "__main__":
    main()
