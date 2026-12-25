"""Telegram transport for the academic demo (private chats only).
Set TELEGRAM_BOT_TOKEN externally; never commit the token.
"""
import json
import os
import time
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError
from demo_credit import Conversation

class TelegramAPI:
    def __init__(self, token):
        if not token or ":" not in token:
            raise ValueError("Configure TELEGRAM_BOT_TOKEN")
        self.base = "https://api.telegram.org/bot" + token + "/"
    def call(self, method, payload):
        req = Request(self.base + method, data=json.dumps(payload).encode(),
                      headers={"Content-Type":"application/json"})
        with urlopen(req, timeout=40) as response:
            result = json.load(response)
        if not result.get("ok"):
            raise RuntimeError("Telegram API error")
        return result.get("result")

class TelegramBot:
    def __init__(self, api, conversation=None):
        self.api = api
        self.conversation = conversation or Conversation()
        self.offset = 0
    def process(self, update):
        message = update.get("message", {})
        if message.get("chat", {}).get("type") != "private":
            return
        user = message.get("from", {})
        if user.get("is_bot") or not isinstance(user.get("id"), int):
            return
        text = message.get("text")
        if not isinstance(text, str):
            return
        try:
            answer = self.conversation.handle(str(user["id"]),text)
            if not isinstance(answer, str):
                # MCP tool responses can contain structured textual content.
                if isinstance(answer, dict) and isinstance(answer.get("content"), list):
                    answer = "\n".join(str(x.get("text","")) for x in answer["content"] if isinstance(x,dict))
                else:
                    answer = json.dumps(answer, ensure_ascii=False)
        except Exception:
            answer = "Service de demonstration indisponible. Reessayez plus tard."
        self.api.call("sendMessage", {"chat_id":message["chat"]["id"],"text":answer[:4000] or "Aucune information."})
    def poll_once(self):
        updates=self.api.call("getUpdates",{"offset":self.offset,"timeout":25,"allowed_updates":["message"]})
        for update in updates:
            # Advance before processing to avoid repeated updates in a running worker.
            self.offset=max(self.offset,update["update_id"]+1)
            self.process(update)
    def run(self):
        while True:
            try:
                self.poll_once()
            except (HTTPError, URLError, TimeoutError, RuntimeError):
                # Do not print URLs, which include the secret token.
                print("Telegram temporairement indisponible.",flush=True)
                time.sleep(3)

if __name__=="__main__":
    token=os.environ.get("TELEGRAM_BOT_TOKEN","")
    if not token:
        raise SystemExit("TELEGRAM_BOT_TOKEN absent. Configurer un bot de test.")
    TelegramBot(TelegramAPI(token)).run()
