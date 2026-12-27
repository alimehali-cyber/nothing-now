# -*- coding: utf-8 -*-
"""Derives the library entries for the clips that are not written by hand.

The hand-written 97 movements in `exercises_{lower,upper,core}.py` are the ones
the planner reaches for first, and their copy is written line by line. The other
583 clips still need a name, a pattern, a level and a set of joint flags before
the player can show them, and this module produces that from the clip name and
the upstream catalog.

The rules are deliberately conservative:

* the name is composed from the hand-written glossary in `glossary_fa.py`,
  equipment last, as Persian gyms say it ("پرس سینه دمبل");
* cues are written once per movement pattern, not invented per exercise;
* every body part tagged as a limitation is one where the movement clearly loads
  that joint, so the filter never hides half the library.

Anything this module cannot classify is refused, loudly, by `build`.
"""

import re

from glossary_fa import PHRASES, EQUIP, WORDS

# ---------------------------------------------------------------- name in Persian

HEAD_WORDS = {
    "squat", "deadlift", "lunge", "press", "row", "curl", "raise", "fly",
    "extension", "pulldown", "pushdown", "plank", "crunch", "bridge", "dip",
    "pullover", "shrug", "sit-up", "step-up", "swing", "clean", "snatch",
    "jerk", "thruster", "carry", "stretch", "run", "walk", "crawl", "kickback",
    "push-up", "pull-up", "chin-up", "pulldown", "rollout", "twist", "hold",
}

TRANSLIT = {
    "a": "ا", "b": "ب", "c": "ک", "d": "د", "e": "اِ", "f": "ف", "g": "گ",
    "h": "ه", "i": "ای", "j": "ج", "k": "ک", "l": "ل", "m": "م", "n": "ن",
    "o": "او", "p": "پ", "q": "ق", "r": "ر", "s": "س", "t": "ت", "u": "او",
    "v": "و", "w": "و", "x": "کس", "y": "ی", "z": "ز",
}


def transliterate(word):
    """A Latin word nobody translated keeps its sound, not its spelling."""
    out = "".join(TRANSLIT.get(ch, ch) for ch in word)
    return out


EQUIP_PHRASES = {
    "ez bar", "ez-bar", "trap bar", "safety bar", "medicine ball", "foam roller",
    "pull-up bar", "ab wheel", "ab roller", "battle rope", "slam ball", "sandbag",
}

STOPWORDS = {"with", "and", "to", "of", "on", "in", "or", "the", "a"}


def singular(word):
    if word.endswith("sses"):
        return word[:-2]
    if word.endswith(("ches", "shes", "xes", "zes")):
        return word[:-2]
    if word.endswith("s") and not word.endswith("ss") and len(word) > 3:
        return word[:-1]
    return word


def phrase_words(name):
    flat = name.lower().replace("(", " ").replace(")", " ").replace("/", " ")
    return re.findall(r"[a-z0-9+'\-]+", flat)


def name_fa(name):
    """Persian gym word order: the movement first, equipment last."""
    words = phrase_words(name)
    heads, modifiers, gear = [], [], []
    index = 0
    while index < len(words):
        hit = None
        for length in (5, 4, 3, 2, 1):
            if index + length > len(words):
                continue
            chunk = " ".join(words[index:index + length])
            candidates = [chunk]
            if length > 1:
                candidates.append(" ".join(words[index:index + length - 1] + [singular(words[index + length - 1])]))
            else:
                candidates.append(singular(chunk))
            for candidate in candidates:
                if candidate in PHRASES:
                    hit = (length, PHRASES[candidate], candidate)
                    break
            if hit:
                break
        if hit:
            length, persian, matched = hit
            (gear if matched in EQUIP_PHRASES else heads).append(persian)
            index += length
            continue

        word = words[index]
        index += 1
        if word in STOPWORDS:
            continue
        token = word
        if token not in WORDS and token not in EQUIP:
            token = singular(token)
        if token in EQUIP:
            gear.append(EQUIP[token])
        elif token in WORDS:
            (heads if token in HEAD_WORDS else modifiers).append(WORDS[token])
        else:
            modifiers.append(transliterate(word))

    parts = []
    for part in heads + modifiers + gear:
        if part and part not in parts:
            parts.append(part)
    return " ".join(parts)


# ---------------------------------------------------------------- classification

PATTERN_RULES = [
    ("REAR_DELT", r"(external|internal) rotation\b"),
    ("MOBILITY", r"stretch|mobility|mobilization|circles|dislocat|cat camel|camel|rotation drill|rock|rocking|opener|hugs|\breach(es|ing)?\b|pose|cobra|mermaid|warm-?up|cooldown|thoracic|pelvic tilt|toe walk|heel walk|swings|pass throughs|range of motion|\btest\b|balance|retraction|chin tuck|neck curl|neck extension|neck flexion|90/90"),
    ("CARDIO", r"treadmill|bike|cycling|elliptical|stair|versaclimber|erg|rowing machine|steady state|ski|swim|freestyle|backstroke|breaststroke|butterfly|arc trainer|assault|\bspin\b|\brun\b|running|hiking|trail|hill climb|long run|tempo run"),
    ("CONDITIONING", r"burpee|mountain climber|jumping jack|jump rope|battle rope|box jump|broad jump|skater|high knees|butt kick|shuttle|sprint|sled|prowler|devil press|bear crawl|crab walk|shadow boxing|pogo|hop|bound|carry|man maker|wall ball|jump|landing|throw|slam|windmill|turkish get-up"),
    ("CALVES", r"calf|soleus|tibialis"),
    ("HAM_CURL", r"leg curl|hamstring curl|nordic"),
    ("QUAD_ISO", r"leg extension|sissy"),
    ("HIP_ABDUCT", r"abduction|adduction|clamshell|monster walk|fire hydrant|lateral band|adductor slide"),
    ("SHRUG", r"shrug"),
    ("REAR_DELT", r"rear delt|face pull|reverse fly|band pull-apart|pull-apart|y raise|y t raise|i raise|w fly|t fly|y-raise|i-raise|w-raise"),
    ("LAT_RAISE", r"lateral raise|side raise|lat raise|lateral rasie|front raise|y-raise|scapular raise"),
    ("BICEPS", r"curl(?!.*leg)|preacher|hammer|spider|concentration|zottman|bayesian|drag curl|wrist|pinch|pronation|supination"),
    ("TRICEPS", r"tricep|skullcrusher|skull crusher|push.?down|push downs|kickback|jm press|tate press|overhead extension|dip.*tricep|straight bar extension|overhead cable extension"),
    ("H_PUSH", r"bench press|chest press|floor press|push-up|push up|dip|fly|pec deck|crossover|cross-over|svend|bench|clock press"),
    ("V_PUSH", r"overhead press|shoulder press|military press|arnold press|z press|landmine press|pike push|handstand|bradford|push press|jerk|cuban|halo|behind.the.neck|anti gravity|press"),
    ("V_PULL", r"pulldown|pull-up|pull up|chin-up|chin up|pullover|muscle.?up|dead hang|towel hang|hang"),
    ("H_PULL", r"row|pull-through"),
    ("HINGE", r"deadlift|romanian|good morning|hip thrust|bridge|swing|hyperextension|back extension|jefferson|zercher|pull-?through|hinge|rack pull|clean|snatch|jerk|frog pump|hip extension|hip press|superman"),
    ("LUNGE", r"lunge|step-up|step up|step-down|step down|split squat|bulgarian"),
    ("SQUAT", r"squat|leg press|hack|thruster|wall sit|pistol|skater squat"),
    ("CORE_LATERAL", r"side plank|copenhagen|suitcase carry|side bend"),
    ("CORE_ANTI_ROT", r"pallof|anti-rotation|wood ?chop|chopper|russian twist|rotation|twist|renegade"),
    ("CORE_FLEX", r"crunch|sit-?up|situp|v-up|leg raise|knee raise|hollow|rollout|toes.to.bar|bicycle|dead bug|knee tuck|pike|bird dog"),
    ("CORE_ANTI_EXT", r"plank|ab wheel|ab roller|l-sit|dragon flag|body saw|support hold"),
]

KIND_RULES = [
    ("MOBILITY", r"stretch|mobility|mobilization|cooldown|warmup|yoga|pilates|circles|dislocat|pose|opener"),
    ("CARDIO", r"treadmill|bike|cycling|elliptical|stair|versaclimber|erg|rowing machine|steady state|ski|swim|run|jog|walk|hike"),
    ("CONDITIONING", r"burpee|mountain climber|jumping jack|jump rope|battle rope|box jump|broad jump|skater|high knees|butt kick|shuttle|sprint|sled|prowler|carry|bear crawl|crab walk|shadow boxing|pogo"),
]

ADVANCED = r"pistol|muscle-up|handstand|planche|front lever|dragon flag|l-sit|nordic|sissy|one-arm|single-arm.*press|deficit.*push|snatch|clean|jerk|hollow|jefferson"
BEGINNER = r"machine|cable|band|assisted|bodyweight|wall|selectorized|incline push|knee push|plank|crunch|bridge|stretch|hold|bird dog|dead bug|cat camel|walk|test|balance"
BARBELL = r"barbell|smith|\bez\b|trap bar|landmine|zercher"

EQUIPMENT_RULES = [
    ("CARDIO_MACHINE", r"treadmill|bike|cycling|elliptical|stair|versaclimber|erg|rowing machine|arc trainer|assault|\bspin\b|ski"),
    ("SUSPENSION", r"suspension|trx"),
    ("SLED", r"sled|prowler"),
    ("MEDICINE_BALL", r"medicine ball|med ball|wall ball"),
    ("BALL", r"stability ball|swiss ball|exercise ball"),
    ("PLATE", r"plate"),
    ("KETTLEBELL", r"kettlebell"),
    ("EZ_BAR", r"\bez\b bar|ez-bar"),
    ("DUMBBELL", r"dumbbell"),
    ("CABLE", r"cable|pulley"),
    ("MACHINE", r"machine|smith|hack|leg press|pec deck|selectorized|calf raise machine"),
    ("BAND", r"band"),
    ("BARBELL", r"barbell|trap bar|landmine|zercher"),
    ("PULLUP_BAR", r"pull-up|chin-up|muscle-up|toes to bar|hanging|rings?"),
    ("BENCH", r"bench|box"),
    ("MAT", r"plank|stretch|mobility|crunch|sit-up|bird dog|dead bug|yoga|pilates|rollout|bridge"),
    ("CHAIR", r"chair|seated.*band"),
    ("TOWEL", r"towel"),
    ("DOORFRAME", r"doorframe|door frame"),
]

SAFETY_RULES = [
    ("KNEE", r"lunge|step-up|step up|split squat|bulgarian|jump|landing|hop|bound|pistol|cossack|sissy|leg extension|hack squat|leg press|deep squat|squat"),
    ("LOW_BACK", r"deadlift|romanian|good morning|zercher|jefferson|back extension|hyperextension|bent over row|bent-over row|clean|snatch|swing|sit-up|hollow"),
    ("SHOULDER", r"overhead|behind-the-neck|military|arnold press|upright row|dip|bench press|push press|jerk|handstand|pike push|lat raise|lateral raise|face pull|snatch"),
    ("WRIST", r"push-up|push up|plank|mountain climber|bear crawl|wrist|handstand|front rack|kip"),
    ("ANKLE", r"jump|hop|bound|sprint|run|calf raise|toe walk|pogo|skater|jump rope|landing"),
    ("HIP", r"cossack|pistol|sumo|lateral lunge|hip abduction|adduction|deep squat"),
]

COMPOUND_HINTS = r"press|squat|deadlift|row|pull-up|chin-up|dip|lunge|clean|snatch|thruster|push-up|step-up|hip thrust|pull-down|pulldown"
UNILATERAL_HINTS = r"single|one-arm|one arm|alternating|lunge|split squat|bulgarian|step-up|step up|pistol|suitcase|bird dog|renegade|copenhagen|slider|kickstand"
ISOMETRIC_HINTS = r"hold|isometric|plank|wall sit|l-sit|hollow|bridge hold"

# ---------------------------------------------------------------- pattern copy

CUES = {
    "SQUAT": (
        ["پاها به عرض شانه، پنجه‌ها کمی بیرون؛ اول لگن عقب، بعد زانو.",
         "کمر صاف و سینه باز بماند؛ اگر لگن می‌چرخد، یک قدم بالاتر بایست."],
        ["Feet about shoulder width, toes slightly out; hips back first, then knees.",
         "Keep the spine neutral and the chest open; if the pelvis tucks, stop higher."],
    ),
    "HINGE": (
        ["وزن نزدیک بدن، کمر صاف؛ حرکت از مفصل لگن، نه از کمر.",
         "پایین که می‌روی، باسن را عقب ببر و کشش همسترینگ را حس کن."],
        ["Weight close to the body, spine neutral; move at the hip, not the lower back.",
         "Send the hips back as you lower and feel the hamstrings load."],
    ),
    "LUNGE": (
        ["زانوی جلو هم‌جهت پنجه، تنه راست و شکم سفت.",
         "قدم را اندازه بگیر؛ زانوی عقب باید به زمین نزدیک شود، نه به آن بچسبد."],
        ["Front knee tracks over the foot, torso upright, trunk braced.",
         "Size the step so the back knee comes close to the floor without resting."],
    ),
    "CALVES": (
        ["حرکت از مچ پا؛ زانو صاف و ثابت بماند.",
         "بالا با کنترل، پایین تا کشش کامل."],
        ["Move at the ankle; the knee stays still and straight.",
         "Rise under control, lower until you feel a full stretch."],
    ),
    "HAM_CURL": (
        ["لگن به نیمکت چسبیده بماند.",
         "انقباض کامل، برگشت آهسته و کنترل‌شده."],
        ["Keep the hips against the pad.",
         "Squeeze at the top, lower slowly under control."],
    ),
    "QUAD_ISO": (
        ["زانو را کامل باز کن و یک لحظه نگه دار.",
         "برگشت را آهسته انجام بده؛ وزنه را پرت نکن."],
        ["Straighten the knee fully and hold for a beat.",
         "Lower slowly; do not let the stack drop."],
    ),
    "HIP_ABDUCT": (
        ["لگن نچرخد؛ فقط ران از پهلو باز شود.",
         "دامنه‌ی کوچک و کنترل‌شده بهتر از دامنه‌ی زیاد با تاب است."],
        ["Keep the pelvis level; only the thigh moves out.",
         "A small controlled range beats a big one with momentum."],
    ),
    "H_PUSH": (
        ["کتف‌ها جمع و پایین؛ آرنج حدود ۴۵ درجه نسبت به تنه.",
         "مچ و آرنج در یک خط بمانند و مسیر تکرار ثابت باشد."],
        ["Shoulder blades set back and down; elbows about 45 degrees from the torso.",
         "Keep the wrist stacked over the elbow and the path repeatable."],
    ),
    "V_PUSH": (
        ["شکم سفت، دنده‌ها پایین؛ کمر قوس برندارد.",
         "میله از جلوی صورت رد شود، نه از جلوی پیشانی."],
        ["Brace the trunk, ribs down; do not arch the lower back.",
         "Let the bar travel past the face, not the forehead."],
    ),
    "H_PULL": (
        ["کشش را با آرنج شروع کن، نه با دست.",
         "تنه ثابت بماند؛ بدون تاب دادن یا کمک گرفتن از کمر."],
        ["Start the pull with the elbow, not the hand.",
         "Keep the torso still; no swinging or help from the lower back."],
    ),
    "V_PULL": (
        ["اول شانه را پایین بیاور، بعد بکش.",
         "سینه بالا و نگاه به جلو؛ گردن جلو نیاید."],
        ["Depress the shoulder first, then pull.",
         "Chest up, eyes forward; do not poke the chin out."],
    ),
    "LAT_RAISE": (
        ["آرنج کمی خم، حرکت تا ارتفاع شانه و نه بالاتر.",
         "بدن را تاب نده؛ وزنه‌ی سبک‌تر با فرم درست بهتر است."],
        ["Elbows slightly bent, raise only to shoulder height.",
         "Do not swing; lighter with good form is the point."],
    ),
    "REAR_DELT": (
        ["کتف‌ها را جمع کن؛ حرکت از شانه‌ی پشت است نه از دست.",
         "گردن آرام و شانه‌ها دور از گوش."],
        ["Squeeze the shoulder blades; the rear delt leads, not the hand.",
         "Neck relaxed, shoulders away from the ears."],
    ),
    "SHRUG": (
        ["شانه را مستقیم بالا ببر، نه چرخاندن.",
         "در بالا یک لحظه نگه دار و آهسته پایین بیا."],
        ["Shrug straight up; do not roll the shoulders.",
         "Hold at the top for a beat, then lower slowly."],
    ),
    "BICEPS": (
        ["آرنج ثابت کنار تنه بماند.",
         "پایین آمدن آهسته‌تر از بالا رفتن باشد."],
        ["Keep the elbow pinned near the torso.",
         "Lower more slowly than you lift."],
    ),
    "TRICEPS": (
        ["آرنج ثابت؛ فقط ساعد حرکت کند.",
         "در پایان، آرنج را کامل باز کن و یک لحظه نگه دار."],
        ["Elbow stays fixed; only the forearm moves.",
         "At the end, straighten fully and hold for a beat."],
    ),
    "CORE_ANTI_EXT": (
        ["شکم سفت و کمر خنثی؛ لگن نچرخد.",
         "نفس بکش و فرم را نگه دار، حتی اگر زمان کوتاه‌تر شود."],
        ["Brace the trunk with a neutral spine; the pelvis does not tilt.",
         "Keep breathing; a shorter, honest hold beats a long sagging one."],
    ),
    "CORE_LATERAL": (
        ["از سر تا پاشنه یک خط صاف.",
         "لگن پایین نیاید؛ اگر می‌آید، روی زانو انجام بده."],
        ["One straight line from head to heels.",
         "Do not let the hips drop; if they do, drop to the knee version."],
    ),
    "CORE_FLEX": (
        ["حرکت از شکم شروع شود، نه از گردن.",
         "دامنه‌ی کنترل‌شده؛ سر را با دست جلو نکش."],
        ["Start the movement from the abs, not the neck.",
         "Control the range; do not pull the head with the hands."],
    ),
    "CORE_ANTI_ROT": (
        ["شانه‌ها و لگن هم‌جهت بمانند.",
         "در برابر چرخش مقاومت کن؛ همین مقاومت، تمرین است."],
        ["Keep shoulders and hips square to each other.",
         "Resist the twist; the resistance is the exercise."],
    ),
    "CONDITIONING": (
        ["ریتم ثابت و نفس منظم؛ فرم را به سرعت ترجیح بده.",
         "اگر فرم خراب شد، سرعت را کم کن یا استراحت کن."],
        ["Steady rhythm and breathing; form beats speed.",
         "If the form breaks, slow down or take the rest."],
    ),
    "CARDIO": (
        ["شدتی که بتوانی حرف بزنی ولی نه آواز بخوانی.",
         "زمان را هفته به هفته و کم بالا ببر."],
        ["An effort where you can talk but not sing.",
         "Add time week by week, in small steps."],
    ),
    "MOBILITY": (
        ["آرام تا انتهای دامنه‌ی راحت برو، نه تا درد.",
         "چند ثانیه نگه دار و رها کن؛ تکان‌های تند لازم نیست."],
        ["Move slowly to the edge of a comfortable range, not into pain.",
         "Hold a few seconds and release; no bouncing needed."],
    ),
}

TEMPO = {
    "MOBILITY": ("آرام، در دامنه‌ی راحت", "slow, comfortable range"),
    "CARDIO": ("یکنواخت و قابل ادامه", "steady and repeatable"),
    "CONDITIONING": ("سریع ولی کنترل‌شده", "fast but controlled"),
}
HOLD_TEMPO = ("۲۰ تا ۴۰ ثانیه نگه‌داشتن", "hold for 20-40 s")
DEFAULT_TEMPO = ("۲ ثانیه پایین، ۱ ثانیه بالا", "2 s down, 1 s up")


def first_match(rules, text, fallback=None):
    for value, pattern in rules:
        if re.search(pattern, text):
            return value
    return fallback


MUSCLE_PATTERN = {
    "Chest": "H_PUSH", "Triceps": "TRICEPS", "Front Delts": "V_PUSH",
    "Side Delts": "LAT_RAISE", "Rear Delts": "REAR_DELT", "Traps": "SHRUG",
    "Lats": "V_PULL", "Upper Back": "H_PULL", "Biceps": "BICEPS",
    "Forearms": "BICEPS", "Core": "CORE_ANTI_EXT", "Obliques": "CORE_ANTI_ROT",
    "Quads": "SQUAT", "Glutes": "HINGE", "Hamstrings": "HINGE",
    "Calves": "CALVES", "Tibialis": "CALVES", "Adductors": "LUNGE",
    "Abductors": "HIP_ABDUCT", "Lower Back": "HINGE", "Hip Flexors": "CORE_FLEX",
    "Neck": "MOBILITY",
}


def pattern_of(name, muscles=None):
    pattern = first_match(PATTERN_RULES, name.lower())
    if pattern is None and muscles:
        for muscle in muscles:
            if muscle["name"] in MUSCLE_PATTERN:
                return MUSCLE_PATTERN[muscle["name"]]
    if pattern is None:
        raise ValueError("cannot classify movement pattern: " + name)
    return pattern


def kind_of(name, pattern):
    kind = first_match(KIND_RULES, name.lower())
    if kind:
        return kind
    if pattern in ("MOBILITY",):
        return "MOBILITY"
    if pattern == "CARDIO":
        return "CARDIO"
    if pattern == "CONDITIONING":
        return "CONDITIONING"
    return "STRENGTH"


def level_of(name, pattern):
    """Training age a movement asks for. Equipment is the strongest signal."""
    lowered = name.lower()
    if re.search(ADVANCED, lowered):
        return "ADVANCED"
    if re.search(BARBELL, lowered) or re.search(r"kettlebell|suspension|rings?\b", lowered):
        return "INTERMEDIATE"
    if re.search(BEGINNER, lowered):
        return "BEGINNER"
    return "BEGINNER"


def equipment_of(name):
    lowered = name.lower()
    found = [value for value, pattern in EQUIPMENT_RULES if re.search(pattern, lowered)]
    if "BARBELL" in found and re.search(r"bench press|squat|overhead press|row", lowered):
        found.append("BENCH" if "bench press" in lowered else "RACK")
    if not found:
        found = ["BODYWEIGHT"]
    # A barbell movement still needs somewhere to put the bar.
    seen, ordered = set(), []
    for item in found:
        if item not in seen:
            seen.add(item)
            ordered.append(item)
    return ordered


def safety_of(name):
    lowered = name.lower()
    return [value for value, pattern in SAFETY_RULES if re.search(pattern, lowered)]


def build(catalog, known_ids):
    """Returns one entry per catalog id that has no hand-written content."""
    by_pattern = {}
    for entry in catalog.values():
        if entry["id"] in known_ids:
            continue
        pattern = pattern_of(entry["name"], entry["muscles"])
        by_pattern.setdefault(pattern, []).append(entry)

    order = {"BEGINNER": 0, "INTERMEDIATE": 1, "ADVANCED": 2}
    derived = []
    for entry in catalog.values():
        if entry["id"] in known_ids:
            continue
        name = entry["name"]
        lowered = name.lower()
        pattern = pattern_of(name, entry["muscles"])
        kind = kind_of(name, pattern)
        level = level_of(name, pattern)
        isometric = bool(re.search(ISOMETRIC_HINTS, lowered))
        cues = CUES[pattern]
        tempo = HOLD_TEMPO if isometric else TEMPO.get(kind, DEFAULT_TEMPO)

        peers = sorted(
            by_pattern.get(pattern, []),
            key=lambda e: order.get(level_of(e["name"], pattern), 0),
        )
        next_id = None
        for peer in peers:
            if peer["id"] != entry["id"] and order[level_of(peer["name"], pattern)] > order[level]:
                next_id = peer["id"]
                break

        derived.append(dict(
            id=entry["id"],
            fa=name_fa(name),
            pattern=pattern,
            level=level,
            equipment=equipment_of(name),
            kind=kind,
            compound=bool(re.search(COMPOUND_HINTS, lowered)) and kind == "STRENGTH",
            unilateral=bool(re.search(UNILATERAL_HINTS, lowered)),
            isometric=isometric,
            tempo=tempo,
            cues=cues,
            safety=safety_of(name),
            next=next_id,
            generated=True,
        ))
    return derived
