def solve(ops):
    st, out = [], []
    for op in ops:
        k = op[0]
        if k == 1:
            x = op[1]
            st.append((x, x if not st or x < st[-1][1] else st[-1][1]))
        elif k == 2:
            st.pop()
        elif k == 3:
            out.append(st[-1][0])
        else:
            out.append(st[-1][1])
    return out
