"""Simulateur local du parcours conversationnel. Aucun service bancaire réel."""
import uuid
import json
from decimal import Decimal, InvalidOperation
from http.client import HTTPConnection

def mcp(tool, args, port=8085):
    # API de demonstration exclusivement locale. Le port injectable facilite le test HTTP.
    connection=HTTPConnection("127.0.0.1",port,timeout=15)
    try:
        connection.request("POST","/api/mcp/demo-credit/"+tool,
                           body=json.dumps(args).encode("utf-8"),
                           headers={"Content-Type":"application/json"})
        with connection.getresponse() as response:
            if response.status != 200:
                raise RuntimeError(f"Erreur HTTP {response.status}")
            payload=json.load(response)
    finally:
        connection.close()
    if payload.get("isError"): raise RuntimeError("Echec MCP")
    return payload

class Conversation:
    def __init__(self, call=mcp):
        self.call=call
        self.pending={}
    def handle(self, identity, message):
        text=message.strip()
        if text.startswith("/link "):
            return self.call("demo_credit_link",{"telegramId":identity,"code":text.split(maxsplit=1)[1]})
        if text.startswith("/credit "):
            try:
                _,amount,months=text.split()
                value=Decimal(amount); months=int(months)
                if not value.is_finite() or not 0<value<=10000000 or not 1<=months<=360:
                    raise ValueError()
            except (ValueError,InvalidOperation):
                return "Montant ou durée invalide"
            self.pending[identity]={"telegramId":identity,"amount":str(value),
                                    "months":months,"requestId":str(uuid.uuid4())}
            return f"Demande fictive : {value} MAD, {months} mois. /confirm ou /cancel."
        if text=="/cancel":
            self.pending.pop(identity,None)
            return "Annulé, aucune demande déposée."
        if text=="/confirm":
            if identity not in self.pending: return "Aucune demande à confirmer."
            result=self.call("demo_credit_confirmed",self.pending[identity])
            self.pending.pop(identity,None)
            return result
        if text=="/status":
            return self.call("demo_credit_status",{"telegramId":identity})
        return "/link CODE | /credit MONTANT MOIS | /confirm | /cancel | /status"

if __name__=="__main__":
    bot=Conversation()
    print("Simulateur local avec identité fictive 1001.")
    while True:
        try:
            msg=input("> ")
            if msg=="/quit":break
            print(bot.handle("1001",msg))
        except EOFError:break
        except Exception as exc: print("Service indisponible :",exc)
