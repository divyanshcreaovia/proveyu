string solve(string num, int k) {
    // remove one digit at a time: the first digit bigger than the next one (or the last digit)
    for (int t = 0; t < k; t++) {
        size_t i = 0;
        while (i + 1 < num.size() && num[i] <= num[i + 1]) i++;
        num.erase(i, 1);
    }
    size_t i = 0;
    while (i < num.size() && num[i] == '0') i++;
    num = num.substr(i);
    return num.empty() ? "0" : num;
}
