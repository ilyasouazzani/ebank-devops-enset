import json, threading, unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from demo_credit import Conversation, mcp
from telegram_bot import TelegramBot
class Stub(BaseHTTPRequestHandler):
    records=[]
    def do_POST(self):
        n=int(self.headers['Content-Length'])
        data=json.loads(self.rfile.read(n)); type(self).records.append((self.path,data))
        body=json.dumps({'content':[{'text':'OK fixture'}], 'isError': data.get('code')=='INVALID'}).encode()
        self.send_response(200); self.send_header('Content-Type','application/json'); self.send_header('Content-Length',str(len(body))); self.end_headers(); self.wfile.write(body)
    def log_message(self,*args): pass
class FakeTelegram:
    def __init__(self): self.messages=[]
    def call(self,method,payload): self.messages.append((method,payload))
class HttpIntegration(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server=ThreadingHTTPServer(('127.0.0.1',0),Stub)
        cls.thread=threading.Thread(target=cls.server.serve_forever,daemon=True); cls.thread.start()
    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown(); cls.server.server_close(); cls.thread.join()
    def setUp(self):
        Stub.records.clear(); self.telegram=FakeTelegram(); self.bot=TelegramBot(self.telegram,Conversation(self.call_mcp))
    def call_mcp(self,tool,args):
        return mcp(tool,args,port=self.server.server_port)
    def message(self,text,identity=1001,chat_type='private'):
        self.bot.process({'message':{'chat':{'type':chat_type,'id':identity},'from':{'id':identity},'text':text}})
    def test_conversation_link_credit_confirm_status(self):
        self.message('/link DEMO'); self.message('/credit 9000 12'); self.assertEqual(len(Stub.records),1)
        self.message('/confirm'); self.message('/confirm'); self.message('/status')
        self.assertEqual([x[0].split('/')[-1] for x in Stub.records],['demo_credit_link','demo_credit_confirmed','demo_credit_status'])
        request=Stub.records[1][1]; self.assertEqual((request['telegramId'],request['amount'],request['months']),('1001','9000',12))
        self.assertTrue(request['requestId'])
    def test_cancel_and_isolation(self):
        self.message('/credit 1000 12'); self.message('/confirm',1002); self.message('/cancel'); self.message('/confirm'); self.assertEqual(Stub.records,[])
    def test_stub_error(self):
        self.message('/link INVALID'); self.assertEqual(len(Stub.records),1); self.assertIn('indisponible',self.telegram.messages[-1][1]['text'])
    def test_group_ignored(self):
        self.message('/status',chat_type='group'); self.assertEqual(Stub.records,[]); self.assertEqual(self.telegram.messages,[])
if __name__=='__main__': unittest.main(verbosity=2)


