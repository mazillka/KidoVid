---
name: kidovid-store-and-site
description: Update the Google Play listing text, release notes (whatsnew) and the GitHub Pages site (landing page and privacy policy) for KidoVid, and keep their URLs correct. Use when features, pricing or privacy behavior change, when the repo is renamed, or before a release.
---

# KidoVid Store Listing and Site

## Where things live

| What | File |
|---|---|
| Play listing text, 4 languages | `docs/play-listing.md` (title 30, short 80, full 4000 characters) |
| "What's new", 4 languages | `distribution/whatsnew/whatsnew-*` (500 characters each) |
| Landing page | `docs/index.html` |
| Privacy policy | `docs/privacy-policy/index.html` |
| Sitemap | `docs/sitemap.xml` |

GitHub Pages serves `/docs` from `main` at `https://mazillka.github.io/<repo-name>/`.

## Rules

- A product change (free or paid, new data use, new permission or SDK) updates the listing, the privacy policy and its "Last Updated" date together.
- Play's **privacy policy URL** must return 200 for any visitor. **Renaming the repo changes the Pages URL and the old one returns 404**, which Google rejects as "Invalid Privacy policy". After a rename, update every URL in `README.md`, `docs/`, and the Play Console privacy field, then resubmit.
- Store listing edits in Play Console are drafts until sent from Publishing overview. Submitting while another review is running restarts that review.
- Never put secrets, personal bank data or payment details in any of these files.

## Verify

```powershell
python scripts/check_store_and_site.py
```

It checks character limits, release-note length, that every local asset the pages reference exists, and that canonical, description and structured data are present. After pushing, confirm the live URL:

```powershell
curl.exe -s -o NUL -w "%{http_code}" https://mazillka.github.io/KidoVid/privacy-policy/
```

Use `kidovid-release-notes` for the wording.
