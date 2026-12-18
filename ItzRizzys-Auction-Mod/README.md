# ItzRizzy's Auction Mod  -  Made by ItzRizzy_
Fabric-Mod (serverseitig) für Minecraft 1.21.11.

Bauen:  ./gradlew build   ->  build/libs/ItzRizzys-Auction-Mod-1.0.0.jar  (in den mods-Ordner vom Server, Fabric API dazu)

Commands
  /auction  oder  /ah                       öffnet das Auktions-Menü (GUI)
  /auction create <mindestgebot> <dauer>   Item in der Hand, Dauer z.B. 30s, 10m, 2h, 1d
  /auction bid <id> <betrag>
  /auction list
  /auction cancel <id>                     nur ohne Gebot
  /bal, /pay <spieler> <betrag>            eingebautes Geld
  /auction eco give <spieler> <betrag>     nur Konsole

Config: config/itzrizzys_auction_mod/config.json (Dauer-Limits, Anti-Snipe, Gebühr, Währung, ...)

Client (Pflicht für Menü/Keybind): Mod auch auf dem eigenen PC installieren.
  Optionen > Steuerung > Tastenbelegung > "ItzRizzy's Mod" > "Menü öffnen" (Standard: K)
  Hauptmenü: Auktionshaus öffnen | Auktion erstellen | Design (eigene Farben, wird lokal gespeichert)
