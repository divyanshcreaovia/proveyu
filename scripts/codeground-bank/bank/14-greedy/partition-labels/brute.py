def solve(s):
    # a cut after position i is allowed when no letter appears on both sides; cut at every allowed place
    out, start = [], 0
    for i in range(len(s)):
        if i == len(s) - 1 or not (set(s[:i + 1]) & set(s[i + 1:])):
            out.append(i + 1 - start)
            start = i + 1
    return out
