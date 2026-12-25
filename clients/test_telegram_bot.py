import unittest
from telegram_bot import TelegramBot
from demo_credit import Conversation

class FakeAPI:
    def __init__(self):
        self.calls=[]
        self.updates=[]
    def call(self,method,payload):
        self.calls.append((method,payload))
        return self.updates if method=="getUpdates" else True

def update(id, user, text, kind="private"):
    return {"update_id":id,"message":{"from":{"id":user},"chat":{"id":user,"type":kind},"text":text}}

class TestTelegram(unittest.TestCase):
    def setUp(self):
        self.api=FakeAPI()
        self.calls=[]
        self.bot=TelegramBot(self.api, Conversation(lambda t,a: self.calls.append((t,a)) or {"ok":True}))
    def test_group_ignored(self):
        self.bot.process(update(1,1,"/status","group"))
        self.assertEqual(self.calls,[])
        self.assertEqual(self.api.calls,[])
    def test_confirm_uses_sender_and_idempotent_request(self):
        self.bot.process(update(1,10,"/credit 1000 12"))
        self.bot.process(update(2,20,"/confirm"))
        self.assertEqual(self.calls,[])
        self.bot.process(update(3,10,"/confirm"))
        self.bot.process(update(4,10,"/confirm"))
        self.assertEqual(len(self.calls),1)
        self.assertEqual(self.calls[0][1]["telegramId"],"10")
        self.assertIn("requestId",self.calls[0][1])
    def test_poll_advances(self):
        self.api.updates=[update(6,10,"/status")]
        self.bot.poll_once()
        self.assertEqual(self.bot.offset,7)
        self.assertEqual(self.calls[0][0],"demo_credit_status")
    def test_error_response(self):
        def error(t,a): raise RuntimeError("secret internal error")
        self.bot.conversation=Conversation(error)
        self.bot.process(update(1,10,"/status"))
        self.assertNotIn("secret",self.api.calls[-1][1]["text"])
if __name__=="__main__": unittest.main(verbosity=2)
