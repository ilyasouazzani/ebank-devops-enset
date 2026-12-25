import unittest
from demo_credit import Conversation
class TestConversation(unittest.TestCase):
    def setUp(self):
        self.calls=[]
        self.bot=Conversation(lambda tool,args: self.calls.append((tool,args)) or {"ok":True})
    def test_abandon(self):
        self.bot.handle("1001","/credit 5000 12")
        self.bot.handle("1001","/cancel")
        self.bot.handle("1001","/confirm")
        self.assertEqual(self.calls,[])
    def test_confirm(self):
        self.bot.handle("1001","/credit 5000 12")
        self.assertEqual(self.calls,[])
        self.bot.handle("1001","/confirm")
        self.bot.handle("1001","/confirm")
        self.assertEqual(len(self.calls),1)
        self.assertEqual(self.calls[0][0],"demo_credit_confirmed")
    def test_other_identity(self):
        self.bot.handle("1001","/credit 5000 12")
        self.bot.handle("1002","/confirm")
        self.assertEqual(self.calls,[])
    def test_invalid_input(self):
        self.bot.handle("1001","/credit -5 12")
        self.bot.handle("1001","/confirm")
        self.assertEqual(self.calls,[])
if __name__=="__main__":unittest.main(verbosity=2)
