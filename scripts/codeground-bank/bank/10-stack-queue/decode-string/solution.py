def solve(s):
    counts, texts = [], []
    cur, k = [], 0
    for c in s:
        if c.isdigit():
            k = k * 10 + int(c)
        elif c == "[":
            counts.append(k)
            texts.append(cur)
            cur, k = [], 0
        elif c == "]":
            inner = "".join(cur) * counts.pop()
            cur = texts.pop()
            cur.append(inner)
        else:
            cur.append(c)
    return "".join(cur)
