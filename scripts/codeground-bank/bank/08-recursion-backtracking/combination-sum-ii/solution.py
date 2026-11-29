def solve(candidates, target):
    cand = sorted(candidates)
    out, cur = [], []

    def go(start, remain):
        if remain == 0:
            out.append(cur[:])
            return
        for i in range(start, len(cand)):
            if cand[i] > remain:
                break
            if i > start and cand[i] == cand[i - 1]:
                continue
            cur.append(cand[i])
            go(i + 1, remain - cand[i])
            cur.pop()

    go(0, target)
    return out
