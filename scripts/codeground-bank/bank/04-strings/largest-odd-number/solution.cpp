string solve(string num) {
    int i = (int) num.size() - 1;
    while (i >= 0 && (num[i] - '0') % 2 == 0) i--;
    return num.substr(0, i + 1);
}
