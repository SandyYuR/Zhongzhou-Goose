import json
from pathlib import Path
from urllib.parse import urlsplit

_metadata = json.loads((Path(__file__).resolve().parents[1] / 'package.json').read_text(encoding='utf-8'))
SITE_BASE = urlsplit(_metadata['homepage']).path


def retired_project_url(url):
    parts = url.path.strip('/').casefold().split('/')
    old_projects = {'fcitx5-android', 'f5a-see-me'}
    if url.hostname == 'sandyyur.github.io':
        return parts[0] in old_projects
    if url.hostname == 'github.com' and parts[0] == 'sandyyur' and len(parts) >= 2:
        return (parts[1] in old_projects or
                len(parts) >= 4 and parts[1] == 'zhongzhou-goose' and
                parts[2] in {'blob', 'tree'} and parts[3] == 'fx-rime-only')
    return False
