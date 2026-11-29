ListNode* solve(ListNode* head) {
    vector<ListNode*> v;
    for (ListNode* p = head; p; p = p->next) v.push_back(p);
    int i = 0, j = (int) v.size() - 1;
    ListNode dummy(0);
    ListNode* t = &dummy;
    while (i <= j) {
        t->next = v[i]; t = v[i]; i++;
        if (i <= j) { t->next = v[j]; t = v[j]; j--; }
    }
    t->next = nullptr;
    return dummy.next;
}
