def solve(nums, target):
    a = sorted(nums)
    n = len(a)
    out = []
    for i in range(n - 3):
        if i > 0 and a[i] == a[i - 1]:
            continue
        if a[i] + a[i + 1] + a[i + 2] + a[i + 3] > target:
            break
        if a[i] + a[n - 3] + a[n - 2] + a[n - 1] < target:
            continue
        for j in range(i + 1, n - 2):
            if j > i + 1 and a[j] == a[j - 1]:
                continue
            ab = a[i] + a[j]
            if ab + a[j + 1] + a[j + 2] > target:
                break
            if ab + a[n - 2] + a[n - 1] < target:
                continue
            lo, hi = j + 1, n - 1
            while lo < hi:
                s = ab + a[lo] + a[hi]
                if s < target:
                    lo += 1
                elif s > target:
                    hi -= 1
                else:
                    out.append([a[i], a[j], a[lo], a[hi]])
                    lo += 1
                    while lo < hi and a[lo] == a[lo - 1]:
                        lo += 1
                    hi -= 1
    return out
