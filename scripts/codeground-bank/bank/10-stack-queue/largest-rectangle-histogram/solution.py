def solve(heights):
    hs = heights + [0]
    st = []
    best = 0
    for i, x in enumerate(hs):
        start = i
        while st and st[-1][1] >= x:
            j, hh = st.pop()
            if hh * (i - j) > best:
                best = hh * (i - j)
            start = j
        st.append((start, x))
    return best
