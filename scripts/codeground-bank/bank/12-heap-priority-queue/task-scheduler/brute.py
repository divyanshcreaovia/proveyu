from functools import lru_cache


def solve(tasks, n):
    letters = sorted(set(tasks))
    start = tuple(tasks.count(c) for c in letters)
    if len(tasks) > 10:  # too big for the search: simulate greedily (run the available task with most copies left)
        cnt, free, t = list(start), [0] * len(letters), 0
        while sum(cnt):
            avail = [i for i in range(len(cnt)) if cnt[i] and free[i] <= t]
            if avail:
                i = max(avail, key=lambda j: cnt[j])
                cnt[i] -= 1
                free[i] = t + n + 1
                t += 1
            else:  # idle until the first task is free again
                t = min(free[j] for j in range(len(cnt)) if cnt[j])
        return t

    @lru_cache(None)
    def best(cnt, cool):  # cool[i]: units to wait before letter i can run again
        if not any(cnt):
            return 0
        tick = tuple(max(0, c - 1) for c in cool)
        options = []
        for i in range(len(cnt)):
            if cnt[i] and cool[i] == 0:
                c2 = list(cnt)
                c2[i] -= 1
                k2 = list(tick)
                k2[i] = n
                options.append(1 + best(tuple(c2), tuple(k2)))
        if not options:  # nothing can run: idle
            options.append(1 + best(cnt, tick))
        return min(options)

    return best(start, tuple(0 for _ in letters))
