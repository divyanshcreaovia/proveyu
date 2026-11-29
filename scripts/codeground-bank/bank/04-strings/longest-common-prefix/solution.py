def solve(words):
    prefix = words[0]
    for w in words[1:]:
        k = 0
        while k < len(prefix) and k < len(w) and prefix[k] == w[k]:
            k += 1
        prefix = prefix[:k]
    return prefix
