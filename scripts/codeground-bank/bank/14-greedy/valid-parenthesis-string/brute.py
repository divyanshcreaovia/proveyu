def solve(s):
    opens = {0}  # every possible number of unmatched "(" so far
    for c in s:
        nxt = set()
        for k in opens:
            if c in "(*":
                nxt.add(k + 1)
            if c in ")*" and k > 0:
                nxt.add(k - 1)
            if c == "*":
                nxt.add(k)
        opens = nxt
    return 0 in opens
