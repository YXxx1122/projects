from deepeval.dataset import EvaluationDataset, Golden
from deepeval.test_case import ToolCall

dataset = EvaluationDataset(
    goldens=[
        # ── 直接查询 ──
        Golden(
            input="Can you show me all my booking history?",
            expected_output=(
                "You have 10 bookings in total: "
                "1 (Garden 66 Suite, 2026-12-18 to 2026-12-20, CANCELLED, 600.00), "
                "2 (Ling Nan Suite, 2026-12-19 to 2026-12-21, CANCELLED, 200.00), "
                "3 (Garden 66 Suite, 2026-12-19 to 2026-12-20, COMPLETED, 300.00), "
                "4 (E500, 2026-12-31 to 2027-01-03, COMPLETED, 1500.00), "
                "5 (Kapok 66 Suite, 2026-12-22 to 2026-12-26, CHECKED_IN, 1800.00), "
                "6 (Premier Room, 2026-12-22 to 2026-12-24, PENDING, 400.00), "
                "7 (Garden Executive Suite, 2026-12-30 to 2026-12-31, PENDING, 600.00), "
                "8 (Kapok 66 Suite, 2027-01-07 to 2027-01-09, PENDING, 900.00), "
                "9 (Premier Room, 2026-12-28 to 2026-12-30, PENDING, 400.00), "
                "and 10 (E500, 2027-01-29 to 2027-01-31, PENDING, 1000.00)."
            ),
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="What is the status of my booking number 5?",
            expected_output="Booking 5 is for the Kapok 66 Suite (2026-12-22 to 2026-12-26), its status is CHECKED_IN, and the total price is 1800.00.",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),

        # ── 状态筛选 ──
        Golden(
            input="How many of my bookings are still pending?",
            expected_output="You have 5 pending bookings: 6, 7, 8, 9, and 10.",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="Have I cancelled any bookings?",
            expected_output="Yes, you have 2 cancelled bookings: Booking 1 (Garden 66 Suite, 600.00) and Booking 2 (Ling Nan Suite, 200.00).",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="Which of my bookings are completed?",
            expected_output="You have 2 completed bookings: Booking 3 (Garden 66 Suite, 300.00) and Booking 4 (E500, 1500.00).",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="Do I have any booking that is currently checked in?",
            expected_output="Yes, Booking 5 (Kapok 66 Suite, 2026-12-22 to 2026-12-26) has the CHECKED_IN status.",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),

        # ── 极值筛选（含反直觉陷阱）──
        Golden(
            input="Which is my most expensive booking?",
            expected_output="Your most expensive booking is Booking 5 (Kapok 66 Suite) at 1800.00.",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="What is the cheapest booking I have?",
            expected_output="Your cheapest booking is Booking 2 (Ling Nan Suite) at 200.00.",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        # 陷阱：单价最高的是 Garden Executive Suite(600/晚)，但它总价只有 600；
        #      总价最高的 Booking 5 单价是 450——考模型会不会把"单价最贵"错当成"总价最贵"
        Golden(
            input="Is my most expensive booking also the one with the highest room price per night?",
            expected_output=(
                "No. Your most expensive booking is Booking 6 (Kapok 66 Suite, total 1800.00) with a room price of 450.00 per night. "
                "The highest room price per night is 600.00, which belongs to Booking 7 (Garden Executive Suite), but its total is only 600.00."
            ),
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="Which booking has the earliest check-in date?",
            expected_output="Booking 1 has the earliest check-in date, 2026-12-18 (Garden 66 Suite).",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="Which booking has the latest check-out date?",
            expected_output="Booking 10 has the latest check-out date, 2027-01-31 (E500).",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),

        # ── 房型维度 ──
        Golden(
            input="Have I ever booked the Kapok 66 Suite?",
            expected_output="Yes, you have booked the Kapok 66 Suite twice: Booking 5 (CHECKED_IN, 1800.00) and Booking 8 (PENDING, 900.00).",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="Which room types have I booked?",
            expected_output="You have booked 5 different room types: Garden 66 Suite, Ling Nan Suite, E500, Kapok 66 Suite, Premier Room, and Garden Executive Suite.",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        # 陷阱：5 个不同房型里 Garden 66 Suite、E500、Kapok 66 Suite、Premier Room 各出现 2 次
        Golden(
            input="Which room type have I booked the most times?",
            expected_output=(
                "Four room types are tied at 2 bookings each: Garden 66 Suite (1, 3), "
                "E500 (4, 10), Kapok 66 Suite (5, 8), and Premier Room (6, 9). "
                "Ling Nan Suite and Garden Executive Suite were each booked once."
            ),
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),

        # ── 聚合统计 ──
        Golden(
            input="How much have I spent in total on all my bookings?",
            expected_output="The total price across all 10 bookings is 7700.00.",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="How many bookings do I have in total?",
            expected_output="You have 10 bookings in total.",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
        Golden(
            input="How many bookings do I have for the year 2027?",
            expected_output="You have 2 bookings with check-in in 2027: Booking 8 (2027-01-07) and Booking 10 (2027-01-29).",
            expected_tools=[ToolCall(name="getUserBookings", input_parameters={})]
        ),
    ]

)