ONES = ["", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Eleven", "Twelve",
        "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"]
TENS = ["", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"]
SCALES = [(10 ** 9, "Billion"), (10 ** 6, "Million"), (1000, "Thousand"), (1, "")]


def three(n):
    words = []
    if n >= 100:
        words += [ONES[n // 100], "Hundred"]
        n %= 100
    if n >= 20:
        words.append(TENS[n // 10])
        n %= 10
    if n:
        words.append(ONES[n])
    return words


def solve(n):
    if n == 0:
        return "Zero"
    words = []
    for value, name in SCALES:
        group = n // value % 1000
        if group:
            words += three(group)
            if name:
                words.append(name)
    return " ".join(words)
