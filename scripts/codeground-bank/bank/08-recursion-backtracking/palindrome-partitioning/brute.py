def solve(s):
    n = len(s)
    found = []
    for mask in range(1 << (n - 1)):          # bit i set: cut after s[i]
        parts, start = [], 0
        for i in range(n - 1):
            if mask >> i & 1:
                parts.append(s[start:i + 1])
                start = i + 1
        parts.append(s[start:])
        if all(p == p[::-1] for p in parts):
            found.append(parts)
    found.sort(key=lambda parts: [len(p) for p in parts])   # shorter first pieces first, then the next piece, ...
    return found
