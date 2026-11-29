def solve(fruits):
    cnt = {}
    left = 0
    for x in fruits:
        cnt[x] = cnt.get(x, 0) + 1
        if len(cnt) > 2:
            y = fruits[left]
            cnt[y] -= 1
            if cnt[y] == 0:
                del cnt[y]
            left += 1
    return len(fruits) - left
