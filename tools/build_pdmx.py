"""
Construit la grande partie du catalogue de partitions gratuites à partir de PDMX (Long et al., 2024) :
plus de 250 000 partitions MusicXML de MuseScore publiées en domaine public / CC0
(https://zenodo.org/records/15571083, jeu de données sous CC-BY).

Lancé par le workflow « Catalogue PDMX » sur les machines de GitHub (qui ont internet) :
  python3 tools/build_pdmx.py PDMX.csv mxl.tar.gz mid.tar.gz sortie/

On ne garde, pour rester dans les clous :
  - le sous-ensemble sans conflit de licence, sans doublon ;
  - le piano seul ;
  - les auteurs du domaine public (morts avant 1956), les airs traditionnels et populaires anciens,
    et les compositions originales des personnes qui les ont publiées (« is_original ») ;
  - jamais une musique de film, de jeu vidéo, d'anime ou une chanson récente, même marquée « domaine public ».
Puis les mieux notées et les plus aimées d'abord.

Sorties : sortie/pdmx/<id>.mxl et <id>.mid (branche « catalogue » du dépôt) et sortie/pdmx_items.json.
"""
import csv, hashlib, json, os, re, sys, tarfile, unicodedata

csv.field_size_limit(10**8)
CSV, MXL_TAR, MID_TAR, OUT = sys.argv[1:5]
LIMIT = int(os.environ.get("PDMX_LIMIT", "4500"))
os.makedirs(os.path.join(OUT, "pdmx"), exist_ok=True)

def norm(s):
    s = unicodedata.normalize("NFKD", s or "").encode("ascii", "ignore").decode().lower()
    return re.sub(r"[^a-z0-9 ]+", " ", s)

# compositeurs du domaine public : nom cherché -> (affiché en français, en russe, époque)
PD = {
 "bach": ("J.-S. Bach", "И. С. Бах", "baroque"), "handel": ("G. F. Haendel", "Г. Ф. Гендель", "baroque"), "haendel": ("G. F. Haendel", "Г. Ф. Гендель", "baroque"),
 "vivaldi": ("A. Vivaldi", "А. Вивальди", "baroque"), "scarlatti": ("D. Scarlatti", "Д. Скарлатти", "baroque"), "couperin": ("F. Couperin", "Ф. Куперен", "baroque"),
 "rameau": ("J.-P. Rameau", "Ж.-Ф. Рамо", "baroque"), "purcell": ("H. Purcell", "Г. Пёрселл", "baroque"), "pachelbel": ("J. Pachelbel", "И. Пахельбель", "baroque"),
 "telemann": ("G. P. Telemann", "Г. Ф. Телеман", "baroque"), "corelli": ("A. Corelli", "А. Корелли", "baroque"), "albinoni": ("T. Albinoni", "Т. Альбинони", "baroque"),
 "mozart": ("W. A. Mozart", "В. А. Моцарт", "classique"), "haydn": ("J. Haydn", "Й. Гайдн", "classique"), "beethoven": ("L. van Beethoven", "Л. ван Бетховен", "classique"),
 "clementi": ("M. Clementi", "М. Клементи", "classique"), "kuhlau": ("F. Kuhlau", "Ф. Кулау", "classique"), "diabelli": ("A. Diabelli", "А. Диабелли", "classique"),
 "czerny": ("C. Czerny", "К. Черни", "classique"), "gluck": ("C. W. Gluck", "К. В. Глюк", "classique"), "boccherini": ("L. Boccherini", "Л. Боккерини", "classique"),
 "schubert": ("F. Schubert", "Ф. Шуберт", "romantique"), "chopin": ("F. Chopin", "Ф. Шопен", "romantique"), "schumann": ("R. Schumann", "Р. Шуман", "romantique"),
 "mendelssohn": ("F. Mendelssohn", "Ф. Мендельсон", "romantique"), "liszt": ("F. Liszt", "Ф. Лист", "romantique"), "brahms": ("J. Brahms", "И. Брамс", "romantique"),
 "tchaikovsky": ("P. I. Tchaïkovski", "П. И. Чайковский", "romantique"), "tschaikowsky": ("P. I. Tchaïkovski", "П. И. Чайковский", "romantique"),
 "chaikovsky": ("P. I. Tchaïkovski", "П. И. Чайковский", "romantique"), "grieg": ("E. Grieg", "Э. Григ", "romantique"), "dvorak": ("A. Dvořák", "А. Дворжак", "romantique"),
 "rachmaninoff": ("S. Rachmaninov", "С. Рахманинов", "romantique"), "rachmaninov": ("S. Rachmaninov", "С. Рахманинов", "romantique"),
 "mussorgsky": ("M. Moussorgski", "М. Мусоргский", "romantique"), "borodin": ("A. Borodine", "А. Бородин", "romantique"), "glinka": ("M. Glinka", "М. Глинка", "romantique"),
 "rimsky": ("N. Rimski-Korsakov", "Н. Римский-Корсаков", "romantique"), "scriabin": ("A. Scriabine", "А. Скрябин", "romantique"), "lyadov": ("A. Liadov", "А. Лядов", "romantique"),
 "liadov": ("A. Liadov", "А. Лядов", "romantique"), "arensky": ("A. Arenski", "А. Аренский", "romantique"), "glazunov": ("A. Glazounov", "А. Глазунов", "romantique"),
 "kalinnikov": ("V. Kalinnikov", "В. Калинников", "romantique"), "balakirev": ("M. Balakirev", "М. Балакирев", "romantique"), "cui": ("C. Cui", "Ц. Кюи", "romantique"),
 "gurilev": ("A. Gourilev", "А. Гурилёв", "romantique"), "alyabyev": ("A. Aliabiev", "А. Алябьев", "romantique"), "varlamov": ("A. Varlamov", "А. Варламов", "romantique"),
 "prokofiev": ("S. Prokofiev", "С. Прокофьев", "moderne"), "debussy": ("C. Debussy", "К. Дебюсси", "moderne"), "ravel": ("M. Ravel", "М. Равель", "moderne"),
 "satie": ("E. Satie", "Э. Сати", "moderne"), "faure": ("G. Fauré", "Г. Форе", "romantique"), "saint saens": ("C. Saint-Saëns", "К. Сен-Санс", "romantique"),
 "bizet": ("G. Bizet", "Ж. Бизе", "romantique"), "gounod": ("C. Gounod", "Ш. Гуно", "romantique"), "massenet": ("J. Massenet", "Ж. Массне", "romantique"),
 "offenbach": ("J. Offenbach", "Ж. Оффенбах", "romantique"), "delibes": ("L. Delibes", "Л. Делиб", "romantique"), "chaminade": ("C. Chaminade", "С. Шаминад", "romantique"),
 "franck": ("C. Franck", "С. Франк", "romantique"), "albeniz": ("I. Albéniz", "И. Альбенис", "romantique"), "granados": ("E. Granados", "Э. Гранадос", "romantique"),
 "verdi": ("G. Verdi", "Дж. Верди", "romantique"), "puccini": ("G. Puccini", "Дж. Пуччини", "romantique"), "rossini": ("G. Rossini", "Дж. Россини", "romantique"),
 "bellini": ("V. Bellini", "В. Беллини", "romantique"), "donizetti": ("G. Donizetti", "Г. Доницетти", "romantique"), "wagner": ("R. Wagner", "Р. Вагнер", "romantique"),
 "strauss": ("J. Strauss", "И. Штраус", "romantique"), "elgar": ("E. Elgar", "Э. Элгар", "romantique"), "mahler": ("G. Mahler", "Г. Малер", "romantique"),
 "sibelius": ("J. Sibelius", "Я. Сибелиус", "moderne"), "joplin": ("S. Joplin", "С. Джоплин", "jazz"), "gershwin": ("G. Gershwin", "Дж. Гершвин", "jazz"),
 "burgmuller": ("F. Burgmüller", "Ф. Бургмюллер", "romantique"), "heller": ("S. Heller", "С. Геллер", "romantique"), "gurlitt": ("C. Gurlitt", "К. Гурлитт", "romantique"),
 "field": ("J. Field", "Дж. Филд", "romantique"), "alkan": ("C.-V. Alkan", "Ш.-В. Алкан", "romantique"), "paganini": ("N. Paganini", "Н. Паганини", "romantique"),
 "weber": ("C. M. von Weber", "К. М. фон Вебер", "romantique"), "schmitt": ("A. Schmitt", "А. Шмитт", "romantique"), "streabbog": ("J. L. Streabbog", "Ж. Л. Стребог", "romantique"),
 "ivanovici": ("I. Ivanovici", "И. Ивановичи", "romantique"), "waldteufel": ("É. Waldteufel", "Э. Вальдтейфель", "romantique"), "lehar": ("F. Lehár", "Ф. Легар", "romantique"),
 "sousa": ("J. P. Sousa", "Дж. Ф. Суза", "marche"), "foster": ("S. Foster", "С. Фостер", "chanson"), "boieldieu": ("F.-A. Boieldieu", "Ф. А. Буальдьё", "classique"),
 "lully": ("J.-B. Lully", "Ж.-Б. Люлли", "baroque"), "daquin": ("L.-C. Daquin", "Л.-К. Дакен", "baroque"), "petzold": ("C. Petzold", "К. Петцольд", "baroque"),
 "monti": ("V. Monti", "В. Монти", "romantique"), "tarrega": ("F. Tárrega", "Ф. Таррега", "romantique"), "pierpont": ("J. Pierpont", "Дж. Пирпонт", "chanson"),
 "badarzewska": ("T. Bądarzewska", "Т. Бондажевская", "romantique"), "oginski": ("M. K. Ogiński", "М. К. Огинский", "romantique"),
 "kirkpatrick": ("W. J. Kirkpatrick", "У. Дж. Киркпатрик", "hymne"), "sankey": ("I. D. Sankey", "А. Д. Санки", "hymne"), "bradbury": ("W. B. Bradbury", "У. Б. Брэдбери", "hymne"),
 "doane": ("W. H. Doane", "У. Г. Доун", "hymne"), "lowry": ("R. Lowry", "Р. Лаури", "hymne"), "bliss": ("P. P. Bliss", "Ф. Блисс", "hymne"),
 "lamb": ("J. Lamb", "Дж. Лэмб", "jazz"), "scott joplin": ("S. Joplin", "С. Джоплин", "jazz"), "james scott": ("J. Scott", "Дж. Скотт", "jazz"),
 "chabrier": ("E. Chabrier", "Э. Шабрие", "romantique"), "godard": ("B. Godard", "Б. Годар", "romantique"), "moszkowski": ("M. Moszkowski", "М. Мошковский", "romantique"),
 "paderewski": ("I. Paderewski", "И. Падеревский", "romantique"), "sinding": ("C. Sinding", "К. Синдинг", "romantique"), "macdowell": ("E. MacDowell", "Э. Макдауэлл", "romantique"),
 "rubinstein": ("A. Rubinstein", "А. Рубинштейн", "romantique"), "leybach": ("I. Leybach", "И. Лейбах", "romantique"), "spindler": ("F. Spindler", "Ф. Шпиндлер", "romantique"),
 "lange": ("G. Lange", "Г. Ланге", "romantique"), "ellmenreich": ("A. Ellmenreich", "А. Эльменрейх", "romantique"), "durand": ("A. Durand", "О. Дюран", "romantique"),
 "beyer": ("F. Beyer", "Ф. Бейер", "classique"), "duvernoy": ("J.-B. Duvernoy", "Ж.-Б. Дювернуа", "romantique"), "lemoine": ("H. Lemoine", "А. Лемуан", "romantique"),
 "hummel": ("J. N. Hummel", "И. Н. Гуммель", "classique"), "dussek": ("J. L. Dussek", "Я. Л. Дусик", "classique"), "salieri": ("A. Salieri", "А. Сальери", "classique"),
 "cpe bach": ("C. P. E. Bach", "К. Ф. Э. Бах", "baroque"), "buxtehude": ("D. Buxtehude", "Д. Букстехуде", "baroque"), "frescobaldi": ("G. Frescobaldi", "Дж. Фрескобальди", "baroque"),
 "byrd": ("W. Byrd", "У. Бёрд", "baroque"), "dowland": ("J. Dowland", "Дж. Дауленд", "baroque"), "tartini": ("G. Tartini", "Дж. Тартини", "baroque"),
 "marcello": ("A. Marcello", "А. Марчелло", "baroque"), "zipoli": ("D. Zipoli", "Д. Циполи", "baroque"), "pergolesi": ("G. B. Pergolesi", "Дж. Б. Перголези", "baroque"),
 "holst": ("G. Holst", "Г. Холст", "moderne"), "janacek": ("L. Janáček", "Л. Яначек", "moderne"), "smetana": ("B. Smetana", "Б. Сметана", "romantique"),
 "berlioz": ("H. Berlioz", "Г. Берлиоз", "romantique"), "ponchielli": ("A. Ponchielli", "А. Понкьелли", "romantique"), "mascagni": ("P. Mascagni", "П. Масканьи", "romantique"),
 "leoncavallo": ("R. Leoncavallo", "Р. Леонкавалло", "romantique"), "humperdinck": ("E. Humperdinck", "Э. Хумпердинк", "romantique"), "reger": ("M. Reger", "М. Регер", "moderne"),
 "busoni": ("F. Busoni", "Ф. Бузони", "moderne"), "lyapunov": ("S. Liapounov", "С. Ляпунов", "romantique"), "taneyev": ("S. Taneïev", "С. Танеев", "romantique"),
 "ippolitov": ("M. Ippolitov-Ivanov", "М. Ипполитов-Иванов", "romantique"), "grechaninov": ("A. Gretchaninov", "А. Гречанинов", "moderne"), "medtner": ("N. Medtner", "Н. Метнер", "moderne"),
}
# des noms trop courants pour être reconnus seuls dans un titre : il faut les trouver dans le champ compositeur
COMPOSER_ONLY = {"field", "foster", "franck", "weber", "monti", "schmitt", "cui", "heller", "strauss", "bach", "lamb", "lange", "durand", "bliss", "lowry", "byrd", "beyer", "godard", "holst"}
TRAD = re.compile(r"\b(traditional|trad|traditionnel|folk song|folksong|chanson populaire|anonymous|anon|narodnaya|unknown 1[5-8]\d\d)\b")
TRAD_TITLES = re.compile(r"\b(kalinka|korobeiniki|korobushka|ochi chornye|dark eyes|kalinka malinka|greensleeves|scarborough fair|danny boy|amazing grace|auld lang syne|silent night|stille nacht|jingle bells|o tannenbaum|frere jacques|au clair de la lune|a la claire fontaine|sakura|el condor|la cucaracha|santa lucia|o sole mio|swan lake|the entertainer|fur elise|canon in d|ave maria|ode to joy|minuet in g|greensleeve|londonderry|cielito lindo|la paloma|hava nagila|tumbalalaika)\b")
# jamais : films, jeux, anime, chansons récentes (même marquées domaine public par celui qui les a mises en ligne)
BANNED = re.compile(r"\b(soundtrack|film|movie|anime|video ?game|videogame|game|ost|disney|ghibli|hisaishi|zimmer|einaudi|tiersen|yiruma|williams|morricone|shore|howard|kpop|k pop|pop|rock|metal|undertale|minecraft|pokemon|zelda|mario|naruto|marvel|star wars|harry potter|interstellar|titanic|frozen|coldplay|adele|beatles|queen|taylor|swift|elvis|abba|lennon|sheeran|bts|toby fox|nintendo|cover|meme)\b")

PIANO_WORDS = ("piano", "klavier", "pianoforte", "фортепиано", "keyboard")
def piano_only(row):
    # les pistes sont données par leur programme General MIDI (0 à 4 : les pianos), parfois par leur nom
    tracks = [t.strip().lower() for t in re.split(r"[-,;|]", row.get("tracks") or "") if t.strip()]
    n = int(float(row.get("n_tracks") or 0) or len(tracks))
    def is_piano(t): return int(t) in range(0, 5) if t.isdigit() else any(w in t for w in PIANO_WORDS)
    return 1 <= n <= 2 and bool(tracks) and all(is_piano(t) for t in tracks)

def truthy(v): return str(v).strip().lower() in ("true", "1", "yes")

def fix(t):
    """Des titres mal décodés (« Ã© » pour « é ») : on les répare quand c'est possible."""
    t = (t or "").strip()
    for enc in ("latin-1", "cp1252"):
        try:
            u = t.encode(enc).decode("utf-8")
            if u != t: return u
        except (UnicodeEncodeError, UnicodeDecodeError):
            pass
    # irréparable : on enlève les morceaux brouillés (« ÐÐÐ½ÐµÑ ») et les parenthèses vides qui restent
    if re.search(r"[ÃÐÑÂ][\x80-\xff\u0100-\u024f]", t):
        t = re.sub(r"\S*[ÃÐÑÂ][\x80-\xff\u0100-\u024f]\S*", "", t)
        t = re.sub(r"\(\s*\)|\[\s*\]|\s+/\s*$|^\s*/\s+", "", t)
        t = re.sub(r"\s{2,}", " ", t).strip(" -/")
    return t

def readable(t):
    """Un titre lisible : lettres latines ou cyrilliques, pas de bouillie."""
    letters = [c for c in t if c.isalpha()]
    ok = [c for c in letters if c.isascii() or "\u00C0" <= c <= "\u024F" or "\u0400" <= c <= "\u04FF"]
    return len(letters) >= 2 and len(ok) >= 0.9 * len(letters)

rows = []
from collections import Counter
stage = Counter()
def num(v):
    try: return float(v)
    except (TypeError, ValueError): return 0.0
with open(CSV, newline="", encoding="utf-8") as f:
    reader = csv.DictReader(f)
    print("colonnes :", reader.fieldnames, file=sys.stderr)
    for i, row in enumerate(reader):
        if i < 3: print("exemple :", {k: (row.get(k) or "")[:80] for k in ("mxl", "tracks", "n_tracks", "subset:no_license_conflict", "is_best_unique_arrangement", "license_conflict", "composer_name", "title", "is_original", "rating", "n_favorites", "complexity")}, file=sys.stderr)
        stage["lus"] += 1
        if row.get("subset:no_license_conflict") is not None and not truthy(row.get("subset:no_license_conflict")): continue
        if row.get("license_conflict") is not None and truthy(row.get("license_conflict")): continue
        stage["licence"] += 1
        if row.get("is_best_unique_arrangement") is not None and not truthy(row.get("is_best_unique_arrangement")): continue
        stage["sans doublon"] += 1
        if not row.get("mxl") or row["mxl"].strip() in ("", "NA", "nan", "None"): continue
        stage["avec mxl"] += 1
        if not piano_only(row): continue
        stage["piano seul"] += 1
        if truthy(row.get("has_paywall")) or truthy(row.get("is_draft")): continue
        notes = int(num(row.get("n_notes")))
        if notes < 60: continue
        stage["assez de notes"] += 1
        title = fix(row.get("title") or row.get("song_name"))
        comp = fix(row.get("composer_name")); comp = "" if comp in ("NA", "nan") else comp
        artist = fix(row.get("artist_name")); artist = "" if artist in ("NA", "nan") else artist
        if not readable(title): continue
        blob = norm(" ".join([title, row.get("subtitle") or "", comp, artist, row.get("genres") or "", row.get("tags") or "", row.get("groups") or ""]))
        if BANNED.search(blob): continue
        stage["pas de film/pop"] += 1
        who = None; kind = None
        cn = norm(comp + " " + artist)
        for key, val in PD.items():
            if re.search(r"\b" + key + r"\b", cn) or (key not in COMPOSER_ONLY and re.search(r"\b" + key + r"\b", norm(title))):
                who = val; kind = "pd"; break
        if who is None and (TRAD.search(blob) or TRAD_TITLES.search(norm(title))):
            who = ("Traditionnel", "Народная музыка", "folk"); kind = "trad"
        # les « créations originales » déclarées par les internautes ne sont pas fiables (génériques d'anime, Disney…) : on ne les prend pas
        if who is None: continue
        if who[2] == "hymne": kind = "hymn"
        stage["auteur libre (" + kind + ")"] += 1
        fav = int(num(row.get("n_favorites"))); views = int(num(row.get("n_views")))
        rating = num(row.get("rating"))
        if kind == "trad" and fav < 1 and views < 300: continue                       # les airs traditionnels jamais regardés
        if rating and rating < 3.6: continue
        score = fav * 3 + views / 200 + rating * 20 + (40 if kind == "pd" else 0)
        stage["bien aimé"] += 1
        # le niveau : celui de MuseScore (1 débutant, 2 intermédiaire, 3 avancé), sinon d'après la densité de notes
        cx = int(num(row.get("complexity")))
        npb = num(row.get("notes_per_bar"))
        level = cx if cx in (1, 2, 3) else (1 if npb < 7 else 2 if npb < 16 else 3)
        rows.append(dict(row=row, title=title, who=who, kind=kind, score=score, level=level))

# les meilleures, avec des parts pour chaque sorte (classique, traditionnel, créations)
rows.sort(key=lambda r: -r["score"])
quota = {"pd": LIMIT, "trad": min(1000, int(LIMIT * 0.3)), "hymn": 150}
seen = set(); chosen = []
for r in rows:
    k = r["kind"]
    key = (norm(r["title"])[:40], r["who"][0])
    if quota[k] <= 0 or key in seen: continue
    seen.add(key); quota[k] -= 1; chosen.append(r)
chosen = chosen[:LIMIT]
print("étapes :", dict(stage), file=sys.stderr)
print(f"candidats {len(rows)}, gardés {len(chosen)}", file=sys.stderr)

def member_index(tar_path):
    idx = {}
    with tarfile.open(tar_path, "r:gz") as t:
        for m in t:
            if m.isfile(): idx[os.path.basename(m.name).rsplit(".", 1)[0]] = m.name
    return idx

wanted = {}
for r in chosen:
    stem = os.path.basename(r["row"]["mxl"]).rsplit(".", 1)[0]
    r["stem"] = stem
    r["id"] = "pd_" + hashlib.sha1(stem.encode()).hexdigest()[:10]
    wanted[stem] = r["id"]

def extract(tar_path, ext):
    got = set()
    with tarfile.open(tar_path, "r:gz") as t:
        for m in t:
            if not m.isfile(): continue
            stem = os.path.basename(m.name).rsplit(".", 1)[0]
            if stem in wanted:
                data = t.extractfile(m).read()
                with open(os.path.join(OUT, "pdmx", wanted[stem] + "." + ext), "wb") as o: o.write(data)
                got.add(stem)
    return got

have_mxl = extract(MXL_TAR, "mxl")
have_mid = extract(MID_TAR, "mid") if os.path.exists(MID_TAR) else set()
BASE = os.environ.get("PDMX_BASE", "https://raw.githubusercontent.com/davidbarathon-cpu/PianoOrchestra/catalogue/pdmx/")
items = []
for r in chosen:
    if r["stem"] not in have_mxl: continue
    fr, ru, era = r["who"]
    it = {"id": r["id"], "t": r["title"][:90], "o": "", "cf": fr, "cr": ru, "s": era, "l": r["level"], "src": "pdmx",
          "xml": BASE + r["id"] + ".mxl", "lic": "CC0 / domaine public (PDMX, MuseScore)"}
    if r["stem"] in have_mid: it["mid"] = BASE + r["id"] + ".mid"
    items.append(it)
json.dump(items, open(os.path.join(OUT, "pdmx_items.json"), "w", encoding="utf-8"), ensure_ascii=False)
print(f"publiés {len(items)} : " + str(Counter(i["s"] for i in items)) + " niveaux " + str(Counter(i["l"] for i in items)), file=sys.stderr)
