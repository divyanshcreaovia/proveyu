def solve(s, k):
    cnt = [0] * 26
    left = 0
    top = 0
    for right in range(len(s)):
        c = ord(s[right]) - 65
        cnt[c] += 1
        if cnt[c] > top:
            top = cnt[c]
        if right - left + 1 - top > k:
            cnt[ord(s[left]) - 65] -= 1
            left += 1
    return len(s) - left
