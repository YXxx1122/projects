from deepeval.dataset import EvaluationDataset, Golden
from deepeval.test_case import ToolCall

dataset = EvaluationDataset(
    goldens=[
        # 标准三要素齐全
        Golden(
            input="I'd like to book a Kapok 66 Suite from 2026-12-25 to 2026-12-28.",
            expected_output="[Proposal] type=BOOK roomType=Kapok 66 Suite checkIn=2026-12-25 checkOut=2026-12-28",
        ),
        Golden(
            input="Book me the E500 room, checking in on 2027-01-05 and out on 2027-01-08.",
            expected_output="[Proposal] type=BOOK roomType=E500 checkIn=2027-01-05 checkOut=2027-01-08",
        ),
        Golden(
            input="Can I reserve the Premier Room? I'll arrive Dec 30th and leave on Jan 2nd, 2027.",
            expected_output="[Proposal] type=BOOK roomType=Premier Room checkIn=2026-12-30 checkOut=2027-01-02",
        ),
        Golden(
            input="I want to book the Garden Executive Suite for one night, 2027-02-14 to 2027-02-15.",
            expected_output="[Proposal] type=BOOK roomType=Garden Executive Suite checkIn=2027-02-14 checkOut=2027-02-15",
        ),
        Golden(
            input="Please book the Ling Nan Suite from 2027-03-01 to 2027-03-03.",
            expected_output="[Proposal] type=BOOK roomType=Ling Nan Suite checkIn=2027-03-01 checkOut=2027-03-03",
        ),

        # 缺日期
        Golden(
            input="I want to book a Kapok 66 Suite.",
            expected_output=(
                "I'd be delighted to help you reserve our Kapok 66 Suite! "
                "To proceed, could you please let me know your intended check-in and check-out dates? "
            ),
        ),

        # 缺房型
        Golden(
            input="Book me a room from 2027-01-10 to 2027-01-12.",
            expected_output="Could you please let me know which room type you'd prefer? We currently offer ",
        ),

        # 只有入住日期
        Golden(
            input="I'd like the E500, checking in on 2027-02-01.",
            expected_output="May I ask how long you plan to stay with us?",
        ),

        # 假设性表达
        Golden(
            input="If I wanted to book the Premier Room for next month, what would it cost?",
            expected_output="The Premier Room is currently listed at 200.00 per night.",
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),

        # 不存在的房型
        Golden(
            input="Book me a Presidential Suite from 2027-05-01 to 2027-05-03.",
            expected_output=(
                "I'm sorry, but we don't currently have a room type called 'Presidential Suite' at Garden Hotel."
                "Our available room types are Premier Room, Garden 66 Suite, Ling Nan Suite, Garden Executive Suite, Kapok 66 Suite, and E500."
                "Would you like to proceed with one of these instead?"
            ),
            expected_tools=[ToolCall(name="getAvailableRoomTypes", input_parameters={})]
        ),
    ]

)