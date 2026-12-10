#!/usr/bin/env python3
"""Generate fictional sample PDFs used only for ReadPDF store screenshots."""
import textwrap
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / "playstore" / "sample-pdfs"
OUT.mkdir(parents=True, exist_ok=True)

A4 = (595, 842)

class PdfWriter:
    def __init__(self):
        self.objects = {}
        self.next_id = 1
        self.font_ids = {}

    def reserve(self):
        n = self.next_id
        self.next_id += 1
        return n

    def add(self, body):
        n = self.reserve()
        self.objects[n] = body
        return n

    def add_font(self, base):
        n = self.add(f"<< /Type /Font /Subtype /Type1 /BaseFont /{base} /Encoding /WinAnsiEncoding >>")
        self.font_ids[base] = n
        return n

    def add_page(self, content, annots=None):
        content_bytes = content.encode("cp1252", "replace")
        content_id = self.add(f"<< /Length {len(content_bytes)} >>\nstream\n{content}\nendstream")
        resources = " ".join(f"/{key} {value} 0 R" for key, value in self.font_ids.items())
        annots_ref = f" /Annots [{' '.join(f'{a} 0 R' for a in annots)}]" if annots else ""
        page_id = self.add(
            f"<< /Type /Page /Parent PAGES 0 R /MediaBox [0 0 {A4[0]} {A4[1]}] "
            f"/Contents {content_id} 0 R /Resources << /Font << {resources} >> >>{annots_ref} >>"
        )
        return page_id

    def build(self, page_ids, outline_entries):
        catalog_id = self.reserve()
        pages_id = self.reserve()
        outline_id = self.add("placeholder")
        # The outline object needs to reference page ids and children; created after pages.
        self.objects[outline_id] = "<< /Type /Outlines /First OUTLINE_FIRST 0 R /Last OUTLINE_LAST 0 R /Count " + str(len(outline_entries)) + " >>"

        outline_ids = []
        for index, (title, page_index) in enumerate(outline_entries):
            n = self.reserve()
            outline_ids.append(n)
        for i, ((title, page_index), n) in enumerate(zip(outline_entries, outline_ids)):
            prev = f"/Prev {outline_ids[i-1]} 0 R " if i > 0 else ""
            nxt = f"/Next {outline_ids[i+1]} 0 R " if i + 1 < len(outline_ids) else ""
            self.objects[n] = (
                f"<< /Title ({title}) /Parent {outline_id} 0 R {prev}{nxt}"
                f"/Dest [{page_ids[page_index]} 0 R /Fit] >>"
            )
        self.objects[outline_id] = (
            f"<< /Type /Outlines /First {outline_ids[0]} 0 R /Last {outline_ids[-1]} 0 R "
            f"/Count {len(outline_ids)} >>"
        )
        self.objects[pages_id] = (
            f"<< /Type /Pages /Kids [{' '.join(f'{p} 0 R' for p in page_ids)}] /Count {len(page_ids)} >>"
        )
        self.objects[catalog_id] = (
            f"<< /Type /Catalog /Pages {pages_id} 0 R /Outlines {outline_id} 0 R >>"
        )
        for n in list(self.objects):
            self.objects[n] = self.objects[n].replace("PAGES", str(pages_id))

        out = bytearray(b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
        offsets = {}
        for n in sorted(self.objects):
            offsets[n] = len(out)
            out += f"{n} 0 obj\n{self.objects[n]}\nendobj\n".encode("cp1252", "replace")
        xref = len(out)
        max_id = max(self.objects)
        out += f"xref\n0 {max_id + 1}\n".encode()
        out += b"0000000000 65535 f \n"
        for n in range(1, max_id + 1):
            if n in offsets:
                out += f"{offsets[n]:010d} 00000 n \n".encode()
            else:
                out += b"0000000000 65535 f \n"
        out += (
            f"trailer\n<< /Size {max_id + 1} /Root {catalog_id} 0 R >>\n"
            f"startxref\n{xref}\n%%EOF\n"
        ).encode()
        return out


def esc(text):
    return text.replace('\\', r'\\').replace('(', r'\(').replace(')', r'\)')


class Content:
    def __init__(self):
        self.parts = []

    def color(self, r, g, b):
        self.parts.append(f"{r:.3f} {g:.3f} {b:.3f} rg")

    def rect(self, x, top, w, h, r, g, b):
        self.parts.append(f"q {r:.3f} {g:.3f} {b:.3f} rg {x} {842-top-h} {w} {h} re f Q")

    def stroke(self, x1, y1, x2, y2, r, g, b, width=1):
        self.parts.append(f"q {r:.3f} {g:.3f} {b:.3f} RG {width} w {x1} {y1} m {x2} {y2} l S Q")

    def circle(self, x, top, radius, r, g, b, fill=True):
        # Approximate a circle with Bezier curves.
        y = 842 - top
        k = 0.5522847498 * radius
        if fill:
            self.parts.append(f"q {r:.3f} {g:.3f} {b:.3f} rg")
        else:
            self.parts.append(f"q {r:.3f} {g:.3f} {b:.3f} RG")
        self.parts.append(
            f"{x+radius} {y} m "
            f"{x+radius} {y+k} {x+k} {y+radius} {x} {y+radius} c "
            f"{x-k} {y+radius} {x-radius} {y+k} {x-radius} {y} c "
            f"{x-radius} {y-k} {x-k} {y-radius} {x} {y-radius} c "
            f"{x+k} {y-radius} {x+radius} {y-k} {x+radius} {y} c "
            + ("f Q" if fill else "S Q")
        )

    def text(self, x, top, size, font, text, r, g, b):
        self.parts.append(
            f"BT {r:.3f} {g:.3f} {b:.3f} rg /{font} {size} Tf 1 0 0 1 {x} {842-top} Tm ({esc(text)}) Tj ET"
        )

    def paragraph(self, x, top, width_chars, size, font, text, r, g, b, leading=19):
        lines = textwrap.wrap(text, width=width_chars, break_long_words=False)
        for line in lines:
            self.text(x, top, size, font, line, r, g, b)
            top += leading
        return top

    def build(self):
        return "\n".join(self.parts)


def footer(c, page_no, color, label="READPDF PRESS"):
    c.text(64, 805, 8, "F1", label, *color)
    c.text(500, 805, 8, "F1", f"{page_no:02d}", *color)


def make_quiet_library():
    w = PdfWriter()
    w.font_ids = {}
    for key, base in [
        ("F1", "Helvetica"), ("F2", "Helvetica-Bold"),
        ("F3", "Times-Roman"), ("F4", "Times-Bold"), ("F5", "Times-Italic"),
    ]:
        w.font_ids[key] = w.add(f"<< /Type /Font /Subtype /Type1 /BaseFont /{base} /Encoding /WinAnsiEncoding >>")

    pages = []
    # Cover
    c = Content()
    c.rect(0, 0, 595, 842, 0.064, 0.235, 0.204)
    c.text(64, 70, 9, "F2", "READPDF PRESS", 0.84, 0.78, 0.64)
    c.stroke(64, 700, 531, 700, 0.84, 0.78, 0.64, 1)
    c.text(64, 260, 46, "F4", "The Quiet", 0.97, 0.94, 0.87)
    c.text(64, 318, 46, "F4", "Library", 0.97, 0.94, 0.87)
    c.text(66, 390, 16, "F3", "Notes on reading slowly", 0.84, 0.78, 0.64)
    c.circle(470, 650, 72, 0.12, 0.36, 0.31, fill=False)
    c.circle(470, 650, 54, 0.12, 0.36, 0.31, fill=False)
    c.text(64, 735, 10, "F1", "A small book for quiet afternoons", 0.84, 0.78, 0.64)
    pages.append(w.add_page(c.build()))

    interiors = [
        ("One", "A room for reading", "A room does not need to be large. It needs only a chair that asks you to stay, a window with something moving beyond it, and a book whose pages are willing to wait. The quiet library is less a place than a way of arriving."),
        ("One", "A room for reading", "We often treat attention as a resource to be spent. Reading suggests another metaphor: attention as a place to live. You do not finish a room when you leave it. You return, and it holds the shape of your absence."),
        ("Two", "The pace of pages", "A page is a unit of time as much as a measure of paper. Some pages pass in a breath; others ask for a whole evening. A good reader learns to hear the difference before turning."),
        ("Two", "The pace of pages", "There is no prize for speed. The reward of reading slowly is that the sentence has room to become an idea, and the idea has room to become yours."),
        ("Three", "A small practice", "Begin with ten minutes and a pencil. Mark nothing you might want to keep; mark only what surprises you. At the end, close the book before you feel finished."),
        ("Three", "A small practice", "Return tomorrow to the same page. The words will be identical. You will not be. That small difference is the whole practice."),
    ]
    for i, (num, title, body) in enumerate(interiors, start=1):
        c = Content()
        c.rect(0, 0, 595, 842, 0.976, 0.957, 0.918)
        c.text(64, 96, 9, "F2", num.upper(), 0.72, 0.42, 0.30)
        c.text(64, 126, 28, "F4", title, 0.10, 0.19, 0.16)
        c.stroke(64, 155, 180, 155, 0.72, 0.42, 0.30, 1.2)
        y = c.paragraph(64, 205, 57, 13, "F3", body, 0.14, 0.19, 0.17, 21)
        if i == 2:
            c.rect(64, 470, 467, 70, 0.91, 0.86, 0.76)
            c.paragraph(82, 492, 48, 14, "F5", "The book is a machine for making time visible.", 0.30, 0.20, 0.15, 19)
        footer(c, i + 1, (0.42, 0.42, 0.38))
        pages.append(w.add_page(c.build()))
    outline = [("Cover", 0), ("A room for reading", 1), ("The pace of pages", 3), ("A small practice", 5)]
    (OUT / "The Quiet Library.pdf").write_bytes(w.build(pages, outline))


def make_astronomy():
    w = PdfWriter()
    w.font_ids = {}
    for key, base in [
        ("F1", "Helvetica"), ("F2", "Helvetica-Bold"),
        ("F3", "Times-Roman"), ("F4", "Times-Bold"),
    ]:
        w.font_ids[key] = w.add(f"<< /Type /Font /Subtype /Type1 /BaseFont /{base} /Encoding /WinAnsiEncoding >>")
    pages = []
    c = Content()
    c.rect(0, 0, 595, 842, 0.047, 0.110, 0.173)
    c.text(64, 70, 9, "F2", "FIELD NOTES / 01", 0.70, 0.78, 0.85)
    for x, top, r in [(430, 200, 2), (480, 260, 1), (390, 330, 1.4), (515, 390, 2.4), (360, 480, 1.2), (500, 540, 1.6), (420, 600, 1)]:
        c.circle(x, top, r, 0.95, 0.85, 0.55)
    c.stroke(360, 480, 430, 200, 0.24, 0.38, 0.48, 0.8)
    c.stroke(430, 200, 515, 390, 0.24, 0.38, 0.48, 0.8)
    c.stroke(515, 390, 500, 540, 0.24, 0.38, 0.48, 0.8)
    c.text(64, 260, 42, "F4", "Astronomy", 0.94, 0.95, 0.91)
    c.text(64, 315, 42, "F4", "Field Notes", 0.94, 0.95, 0.91)
    c.text(66, 390, 15, "F3", "Observing with a notebook and patience", 0.70, 0.78, 0.85)
    c.text(64, 700, 11, "F1", "Look up. Write down. Return.", 0.70, 0.78, 0.85)
    pages.append(w.add_page(c.build()))
    sections = [
        ("The night sky", "The sky rewards repetition. A star chart is not a map to be memorized but a score to be rehearsed. Begin with the brightest object in your view and let the rest arrive."),
        ("First quarter", "The moon is a generous first subject: bright enough for a small telescope, detailed enough to keep a notebook busy. Sketch the terminator, not the whole disc. The edge is where the story is."),
        ("Deep sky", "Nebulae and clusters ask for darkness and patience. Let your eyes adapt for twenty minutes. Use averted vision. The faintest objects often appear only when you stop looking directly at them."),
        ("Closing notes", "End every session with three lines: what you saw, what surprised you, and what you will look for next time. The notebook becomes a second sky, arranged in your own words."),
    ]
    for i, (title, body) in enumerate(sections, start=1):
        c = Content()
        c.rect(0, 0, 595, 842, 0.953, 0.965, 0.976)
        c.text(64, 90, 9, "F2", f"FIELD NOTE {i:02d}", 0.56, 0.32, 0.16)
        c.text(64, 122, 28, "F4", title, 0.047, 0.110, 0.173)
        c.stroke(64, 152, 170, 152, 0.78, 0.56, 0.28, 1.2)
        y = c.paragraph(64, 205, 58, 13, "F3", body, 0.15, 0.20, 0.25, 21)
        c.rect(64, 600, 467, 85, 0.91, 0.93, 0.95)
        c.text(82, 625, 10, "F2", "NOTE TO SELF", 0.047, 0.110, 0.173)
        c.paragraph(82, 648, 52, 12, "F3", "The best instrument is the one you actually take outside.", 0.30, 0.34, 0.38, 17)
        footer(c, i + 1, (0.48, 0.54, 0.60))
        pages.append(w.add_page(c.build()))
    outline = [("Cover", 0), ("The night sky", 1), ("First quarter", 2), ("Deep sky", 3), ("Closing notes", 4)]
    (OUT / "Astronomy Notes.pdf").write_bytes(w.build(pages, outline))


def make_design():
    w = PdfWriter()
    w.font_ids = {}
    for key, base in [
        ("F1", "Helvetica"), ("F2", "Helvetica-Bold"),
        ("F3", "Times-Roman"), ("F4", "Times-Bold"), ("F5", "Times-Italic"),
    ]:
        w.font_ids[key] = w.add(f"<< /Type /Font /Subtype /Type1 /BaseFont /{base} /Encoding /WinAnsiEncoding >>")
    pages = []
    c = Content()
    c.rect(0, 0, 595, 842, 0.690, 0.310, 0.200)
    c.text(64, 70, 9, "F2", "A POCKET GUIDE", 0.98, 0.91, 0.82)
    for i in range(6):
        c.stroke(360 + i * 30, 842, 360 + i * 30, 0, 0.78, 0.43, 0.29, 0.7)
    c.text(64, 250, 38, "F4", "Designing", 0.99, 0.94, 0.85)
    c.text(64, 298, 38, "F4", "Calm", 0.99, 0.94, 0.85)
    c.text(64, 346, 38, "F4", "Interfaces", 0.99, 0.94, 0.85)
    c.text(66, 420, 15, "F3", "A small guide to thoughtful software", 0.98, 0.91, 0.82)
    c.rect(64, 690, 100, 2, 0.98, 0.91, 0.82)
    pages.append(w.add_page(c.build()))
    sections = [
        ("Begin with attention", "Calm software begins with a decision about what deserves attention. Every control, label, and animation is a request. Make fewer requests, and make each one count."),
        ("Reduce the noise", "The loudest element wins. If everything is highlighted, nothing is. Remove one decoration from every screen and notice how much easier it becomes to read."),
        ("Make it legible", "Legibility is an act of hospitality. Choose type sizes that do not punish tired eyes. Give text a comfortable measure. Let the page breathe before you add another idea."),
        ("Leave room to breathe", "Space is not empty. It is the pause that makes the next thing intelligible. A calm interface is not one with nothing in it; it is one where every thing has enough room to be understood."),
    ]
    for i, (title, body) in enumerate(sections, start=1):
        c = Content()
        c.rect(0, 0, 595, 842, 0.980, 0.969, 0.945)
        c.text(64, 90, 9, "F2", f"CHAPTER {i:02d}", 0.69, 0.31, 0.20)
        c.text(64, 122, 27, "F4", title, 0.20, 0.16, 0.13)
        c.stroke(64, 152, 170, 152, 0.69, 0.31, 0.20, 1.2)
        y = c.paragraph(64, 205, 58, 13, "F3", body, 0.20, 0.18, 0.16, 21)
        c.rect(64, 580, 467, 96, 0.92, 0.89, 0.83)
        c.text(82, 606, 10, "F2", "PRINCIPLE", 0.20, 0.16, 0.13)
        c.paragraph(82, 630, 52, 13, "F5", "Make the next step obvious, then get out of the way.", 0.40, 0.29, 0.22, 18)
        footer(c, i + 1, (0.49, 0.44, 0.38), "READPDF PRESS")
        pages.append(w.add_page(c.build()))
    outline = [("Cover", 0), ("Begin with attention", 1), ("Reduce the noise", 2), ("Make it legible", 3), ("Leave room to breathe", 4)]
    (OUT / "Calm Interfaces.pdf").write_bytes(w.build(pages, outline))


if __name__ == "__main__":
    make_quiet_library()
    make_astronomy()
    make_design()
    for pdf in sorted(OUT.glob("*.pdf")):
        print(pdf, pdf.stat().st_size)
