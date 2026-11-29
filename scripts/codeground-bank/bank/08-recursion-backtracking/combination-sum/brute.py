def solve(candidates, target):
    # choose a count for every candidate in turn (never over target), keep the choices that hit target
    out = []

    def go(i, remain, combo):
        if i == len(candidates):
            if remain == 0:
                out.append(sorted(combo))
            return
        c = candidates[i]
        for k in range(remain // c + 1):
            go(i + 1, remain - k * c, combo + [c] * k)

    go(0, target, [])
    return sorted(out)
