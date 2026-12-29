# Makes assets/cities.txt: well-known cities with their number at GeoNames, country, place and time zone. The phone itself knows their names in every language by the time zone.
import json, subprocess, sys

Z = """Europe/London America/New_York Europe/Paris Asia/Tokyo Europe/Moscow Asia/Dubai Europe/Istanbul America/Los_Angeles Europe/Berlin Europe/Madrid Europe/Rome Asia/Singapore Asia/Hong_Kong Asia/Bangkok Asia/Seoul Asia/Shanghai Australia/Sydney America/Toronto America/Chicago America/Mexico_City America/Sao_Paulo America/Argentina/Buenos_Aires Europe/Kyiv Europe/Warsaw Europe/Prague Europe/Vienna Europe/Amsterdam Europe/Athens Europe/Lisbon Europe/Stockholm Europe/Minsk Asia/Tbilisi Asia/Yerevan Asia/Almaty Asia/Tashkent Asia/Jerusalem Africa/Cairo Asia/Kolkata Asia/Jakarta Asia/Manila Africa/Johannesburg Pacific/Auckland""".split()
out = []
for z in Z:
    n = z.split("/")[-1].replace("_", " ")
    d = json.loads(
        subprocess.run(
            [
                "curl",
                "-sG",
                "https://geocoding-api.open-meteo.com/v1/search",
                "--data-urlencode",
                "name=" + n,
                "-d",
                "count=20",
                "-d",
                "language=en",
                "-d",
                "format=json",
            ],
            capture_output=True,
            text=True,
        ).stdout
    )
    r = [x for x in d.get("results", []) if x.get("feature_code", "").startswith("PPL")]
    if not r:
        print("nothing for", z)
        continue
    b = max(r, key=lambda x: x.get("population") or 0)
    print(
        z,
        b["name"],
        b["country_code"],
        b.get("timezone"),
        b.get("population"),
        b["id"],
        file=sys.stderr,
    )
    out.append(
        f"{b['id']}|{b['country_code']}|{round(b['latitude'],4)}|{round(b['longitude'],4)}|{z}"
    )
open(sys.argv[1], "w").write("\n".join(out) + "\n")
print(len(out))
