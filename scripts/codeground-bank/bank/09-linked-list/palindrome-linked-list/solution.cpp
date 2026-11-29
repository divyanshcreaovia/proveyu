bool solve(ListNode* head) {
    vector<int> v;
    for (ListNode* p = head; p; p = p->next) v.push_back(p->val);
    for (size_t i = 0, j = v.size(); i + 1 < j; i++, j--)
        if (v[i] != v[j - 1]) return false;
    return true;
}
