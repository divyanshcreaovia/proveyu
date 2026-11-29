vector<int> solve(vector<int>& digits) {
    vector<int> r(digits.rbegin(), digits.rend());
    int carry = 1;
    for (size_t i = 0; i < r.size() && carry; i++) {
        int s = r[i] + carry;
        r[i] = s % 10;
        carry = s / 10;
    }
    if (carry) r.push_back(carry);
    reverse(r.begin(), r.end());
    return r;
}
