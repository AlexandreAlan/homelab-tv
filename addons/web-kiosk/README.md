# Web Kiosk

## What it does

Shows one or more pages, full screen, like the notebook or monitor people leave open with Grafana,
Zabbix, a weather board, or anything else already reachable from the TV's network. No address bar,
no navigation: it is a kiosk, not a browser. With more than one page it rotates between them on its
own timer - its own rotation, not a dependency on the page's own "playlist" feature (if it even has
one), so it works the same for any mix of pages. The remote's OK/Center jumps to the next page right
away (or reloads, with only one page); Back exits, same as any other app.

The pages (and timing) come from a `config.json` pushed over ADB when you install it - never typed
on the TV with a remote, and never committed to this repository.

## Setting it up

1. Copy `config.example.json` to `config.json`. For one page:
   ```json
   {
       "url": "https://grafana.example.com/d/your-dashboard?kiosk",
       "refresh_seconds": 300,
       "zoom": 100
   }
   ```
   For more than one, rotating between them:
   ```json
   {
       "pages": [
           {"url": "https://grafana.example.com/d/your-dashboard?kiosk", "zoom": 70},
           {"url": "https://zabbix.example.com/dashboards/some-id?kiosk=1", "zoom": 100, "scroll_seconds": 10}
       ],
       "rotate_seconds": 60
   }
   ```
   - `zoom` is per page (or at the top level for a single page), 10 to 200 (percent, default 100).
     A page taller than the TV's screen has no scrollbar a remote can drive, so if its bottom is
     cut off, lower this (try 70, then adjust) until it all fits - the same effect as Ctrl/Cmd and
     `-` in a desktop browser. There is no way to detect "does it all fit" and shrink it
     automatically: most dashboards, Grafana included, scroll a `<div>` of their own rather than the
     page itself, so the page's own height never actually reports the content being cut off. This is
     a manual knob, not a bug - and different pages often need a different value.
   - `scroll_seconds` is per page, optional; `0` or left out means the page never scrolls on its own.
     For a page with too many rows to all fit at a readable zoom (a dashboard with one row per
     server, say, where there could be dozens), set a zoom you can actually read and a
     `scroll_seconds` instead: every that many seconds it pages down one screenful, the same key a
     keyboard's Page Down sends - whatever actually scrolls on that page (the window, or a
     dashboard's own inner scrolling area) reacts the same way it would to a real remote or
     keyboard, so this works without knowing anything about that page's layout. It starts over at
     the top each time the page (re)loads - on `rotate_seconds`, with more than one page, or on
     `refresh_seconds`, with one.
   - `rotate_seconds` (only with more than one page) is how long each page stays up before moving to
     the next one; 60 if left out, never under 5. A dashboard's own auto-refresh (Grafana's `&refresh=1m`
     in the URL, for example) keeps its data current on its own while it is up - this is only about
     which page is showing.
   - `refresh_seconds` (only with a single page) reloads it from scratch every so often; `0` or left
     out means never. With more than one page this is not used - rotating already loads each page
     fresh every time it comes back around.
   - Many dashboards (Grafana's `?kiosk` query string, for example) have their own "kiosk mode" that
     hides their own menus and toolbars - worth adding to every page's URL here, since otherwise that
     chrome eats into the screen (and, for Grafana, hides any playlist controls it had - this add-on's
     own rotation replaces that, so it does not matter that they are hidden).
2. Install it:
   ```sh
   TV_HOST=<tv ip> addons/web-kiosk/install.sh config.json
   ```
3. Press Home on the TV and answer **Show** when the launcher asks about the new card.

Re-run `install.sh` with a new `config.json` any time you want to change the pages.

## Permissions

| Permission | Why |
|---|---|
| Internet (`INTERNET`) | To load the pages `config.json` points to, and nothing else: no telemetry, no update checks, no ads. |

One component only the ADB shell can use: `ConfigProvider` takes `config.json` on firmware that
locks the shell out of `Android/data` (the same fallback `install.sh` uses for the launcher's own
themes).

## Notes

- `config.json` never leaves your TV and is never committed here - `.gitignore` keeps it out, same
  as `local.properties`.
- This add-on does not know what Grafana, Zabbix, or any other dashboard is: it loads whatever URLs
  you give it, so it works for any pages you'd otherwise leave open on a notebook.
