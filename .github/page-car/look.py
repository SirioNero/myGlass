#!/usr/bin/env python3
"""look.py <png> <en|it>: the dashboard of the house as a page about as large as Plancia's inside myCar at 1920x720
(240 dpi, the dock on the left, myCar's thin bar on top), dark, signed in as myCar's Plancia signs in (window.externalApp)
and without Home Assistant's sidebar, which Plancia hides. Only a quick look at the house: the photo is myCar's."""
import json
import os
import sys

from playwright.sync_api import sync_playwright

png, language = sys.argv[1], sys.argv[2]
TOKEN = json.dumps(os.environ["HA_TOKEN"])
SIGN_IN = """
window.externalApp = {
  getExternalAuth(payload) {
    const callback = JSON.parse(payload).callback;
    setTimeout(() => window[callback](true, { access_token: %s, expires_in: 1800 }), 0);
  },
  revokeExternalAuth(payload) { window[JSON.parse(payload).callback](true); },
};
localStorage.setItem("dockedSidebar", JSON.stringify("always_hidden"));
""" % TOKEN

with sync_playwright() as p:
    browser = p.chromium.launch()
    context = browser.new_context(viewport={"width": 1180, "height": 436}, device_scale_factor=1.5,
                                  color_scheme="dark", locale="it-IT" if language == "it" else "en-US")
    context.add_init_script(SIGN_IN)
    page = context.new_page()
    page.goto("http://localhost:8123/?external_auth=1")
    page.wait_for_timeout(15000)
    page.screenshot(path=png)
    browser.close()
print(f"{png}: the house, {language}")
