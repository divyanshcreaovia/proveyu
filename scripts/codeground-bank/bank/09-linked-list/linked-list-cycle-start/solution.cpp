int solve(ListNode* head) {
    ListNode *slow = head, *fast = head;
    while (fast && fast->next) {
        slow = slow->next; fast = fast->next->next;
        if (slow == fast) {
            int i = 0;
            for (ListNode* p = head; p != slow; p = p->next, slow = slow->next) i++;
            return i;
        }
    }
    return -1;
}
