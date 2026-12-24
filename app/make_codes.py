"""Factory step: create new unclaimed tags.

    python make_codes.py 10 > batch1.csv

Print the code on the card in the box, the finder link as a QR sticker on the tag,
and write the device key into that tag's firmware. Keys are stored only as hashes,
so this output is the one time you can read them.
"""
import sys
from contextlib import closing

import server


def main():
    count = int(sys.argv[1]) if len(sys.argv) > 1 else 1
    server.init_db()
    with closing(server.connect()) as con, con:
        print("code,device_key,finder_path")
        for _ in range(count):
            code, device_key, public_id = server.create_tag(con)
            print(f"{code},{device_key},/t/{public_id}")


if __name__ == "__main__":
    main()
