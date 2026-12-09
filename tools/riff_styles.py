"""Les styles de Riffmaker (« Jouer en direct », v7.20) pour le jeu libre de Piano Orchestra.

Riffmaker fabrique ses 192 styles (48 genres × 4 : posé, classique, autre couleur, qui pousse) avec
style_vivant.style_du_genre ; ce script les écrit en format compact dans app/src/main/assets/riffstyles :
  index.json  : [{id, genre, fam, v, nom, ru, tempo, mode}]
  <id>.json   : {L, pistes: [[nom, canal, programme, bas, haut]], parties: {partie: {n, m, m2, b, de}}}
  où m, m2, b sont des listes plates de 7 entiers par note : piste, début, durée, force, hauteur, rôle, fondamentale
  (rôle : -1 batterie, 0 fondamentale, 1 tierce, 2 quinte, 3 septième, 100+i note à i demi-tons de la fondamentale).

Usage : python tools/riff_styles.py <dossier Riffmaker> [dossier des styles déjà fabriqués]
"""
import json, os, sys

RU = {
 "blues": "Блюз", "rock_garage": "Гаражный рок", "hard_rock": "Хард-рок", "hard_glam": "Хард-рок 80-х", "pop_punk": "Поп-панк",
 "pop_rock": "Поп-рок", "punk": "Панк-рок", "grunge": "Альтернатива / гранж", "rock_classique": "Классический рок",
 "rock_fm": "Стадионный рок", "rock_francais": "Французский рок", "rock_indie": "Инди-рок", "rock_sudiste": "Южный рок",
 "rockabilly": "Рок-н-ролл / рокабилли", "ska_punk": "Ска-панк", "stoner": "Стоунер / дум", "death_melo": "Мелодик-дэт / блэк",
 "folk_metal": "Фолк-метал", "nordique": "Северный фолк / викинг", "heavy_metal": "Хэви-метал", "metal": "Метал",
 "metal_indus": "Индастриал-метал", "djent": "Современный метал / джент", "metal_prog": "Прог-метал",
 "metal_goth": "Симфо-готик-метал", "metalcore": "Металкор", "nu_metal": "Ню-метал", "power_metal": "Пауэр-метал",
 "thrash": "Трэш-метал", "cinematique": "Эпика / кино", "acoustique": "Акустика / фолк", "ballade": "Баллада",
 "ballade_piano": "Баллада: рояль и голос", "power_ballade": "Рок-баллада", "chanson": "Французский шансон", "country": "Кантри",
 "pop_moderne": "Современный поп", "soul": "Соул / ритм-н-блюз", "synthpop": "Синти-поп / электро", "bossa": "Босса-нова",
 "celtique": "Кельтская / ирландская", "disco": "Диско", "funk": "Фанк", "hiphop": "Хип-хоп", "lofi": "Лоу-фай / чилл",
 "reggae": "Регги", "jazz_swing": "Свинг / джаз", "edm": "Электроника / EDM",
}
VAR_RU = ["спокойный", "классический", "другой цвет", "напористый"]


def role(r):
    if r is None:
        return -1
    k = r[0]
    return {"r": 0, "t": 1, "q": 2, "s": 3}.get(k, 100 + (r[1] if len(r) > 1 else 0))


def flat(notes):
    out = []
    for pi, d, du, v, h, r, f in notes:
        out += [pi, int(d), int(du), int(v), int(h), role(r), int(f or 0)]
    return out


def main():
    riff = sys.argv[1]
    sys.path.insert(0, os.path.join(riff, "lib"))
    sys.path.insert(0, riff)
    from accompagnateur import style_vivant as sv
    src = sys.argv[2] if len(sys.argv) > 2 else "/tmp/stybib"
    dst = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "riffstyles")
    os.makedirs(dst, exist_ok=True)
    index = []
    for genre, nom, fam in sv.genres():
        for i in range(4):
            st = sv.style_du_genre(genre, i, src)
            sid = f"{genre}_{i + 1}"
            parts = {}
            for k, P in st["parties"].items():
                e = {"n": P["mesures"]}
                if "de" in P:
                    e["de"] = P["de"]
                else:
                    e["m"] = flat(P["motif"])
                    if P.get("motif2"):
                        e["m2"] = flat(P["motif2"])
                    if P.get("break"):
                        e["b"] = flat(P["break"])
                parts[k] = e
            data = {"L": st["ticks_mesure"],
                    "pistes": [[p["nom"], p["canal"], p["programme"], p["plage"][0], p["plage"][1]] for p in st["pistes"]],
                    "parties": parts}
            with open(os.path.join(dst, sid + ".json"), "w", encoding="utf-8") as f:
                json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
            tempo = int(st["tempo"])
            index.append({"id": sid, "genre": genre, "fam": fam, "v": i + 1, "nom": nom, "ru": RU.get(genre, nom),
                          "var_ru": VAR_RU[i], "var": sv.VARIANTES[i][0], "tempo": tempo, "mode": st.get("mode", "majeur")})
    with open(os.path.join(dst, "index.json"), "w", encoding="utf-8") as f:
        json.dump(index, f, ensure_ascii=False, separators=(",", ":"))
    print(len(index), "styles")


if __name__ == "__main__":
    main()
