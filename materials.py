"""Find small, attributable excerpts from the user's study materials."""
import json
import re
from collections import Counter
from dataclasses import dataclass
from math import log
from pathlib import Path

STOP_WORDS = set(
    "какие какой является определите относится говорится основные относятся "
    "следующих следующий существуют включает определение соответствии признаков"
    .split()
)


def terms(text):
    words = re.findall(r"[а-яa-z0-9]{4,}", text.casefold().replace("ё", "е"))
    return {word[:6] for word in words if word not in STOP_WORDS}


@dataclass(frozen=True)
class Excerpt:
    title: str
    label: str
    text: str
    kind: str
    words: frozenset


def read_pages(path):
    if path.suffix.casefold() == ".json":
        book = json.loads(path.read_text(encoding="utf-8-sig"))
        return book["title"], book.get("kind", "secondary"), [
            (page["label"], page["text"]) for page in book["pages"]
        ]
    return path.stem, "secondary", [("Текст", path.read_text(encoding="utf-8-sig"))]


class Corpus:
    def __init__(self, path):
        excerpts = []
        documents = 0
        for file in sorted(Path(path).iterdir()):
            if file.suffix.casefold() not in {".txt", ".md", ".json"} or not file.is_file():
                continue
            try:
                title, kind, pages = read_pages(file)
                if not isinstance(title, str) or not title.strip():
                    raise ValueError("пустое название")
                if kind not in {"primary", "secondary"}:
                    raise ValueError("неизвестный тип материала")
                if any(not isinstance(label, str) or not isinstance(text, str) for label, text in pages):
                    raise ValueError("у фрагмента должны быть подпись и текст")
            except (OSError, ValueError, KeyError, TypeError) as error:
                raise ValueError("Проверь формат материала: " + file.name) from error
            documents += 1
            for label, text in pages:
                words = text.split()
                for start in range(0, len(words), 84):
                    sample = " ".join(words[start:start + 108])
                    excerpts.append(Excerpt(title, label, sample, kind, frozenset(terms(sample))))
                    if start + 108 >= len(words):
                        break
        self.excerpts = tuple(excerpts)
        self.documents = documents
        self.frequency = Counter(term for excerpt in excerpts for term in excerpt.words)

    def find(self, question):
        focus = terms(question["q"] + " " + question["correct"])
        context = terms(question["topic"])
        candidates = []
        for excerpt in self.excerpts:
            matches = focus & excerpt.words
            if not matches:
                continue
            relevance = sum(1 + log((len(self.excerpts) + 1) / (self.frequency[word] + 1)) for word in matches)
            relevance += .35 * len(context & excerpt.words)
            candidates.append((relevance, excerpt))
        candidates.sort(key=lambda result: result[0], reverse=True)
        primary = [item for _, item in candidates if item.kind == "primary"]
        secondary = [item for _, item in candidates if item.kind == "secondary"]
        selected = primary[:3] + secondary[:max(1, 4 - len(primary))]
        if not secondary:
            selected = primary[:4]
        return [
            {"id": "S" + str(index), "title": item.title, "label": item.label, "text": item.text, "kind": item.kind}
            for index, item in enumerate(selected, start=1)
        ]
