def solve(s):
    result, sign, num = 0, 1, 0
    st = []
    for c in s:
        if "0" <= c <= "9":
            num = num * 10 + ord(c) - 48
        elif c == "+" or c == "-":
            result += sign * num
            num = 0
            sign = 1 if c == "+" else -1
        elif c == "(":
            st.append(result)
            st.append(sign)
            result, sign = 0, 1
        elif c == ")":
            result += sign * num
            num = 0
            result = st.pop() * result + st.pop()
            sign = 1
    return result + sign * num
